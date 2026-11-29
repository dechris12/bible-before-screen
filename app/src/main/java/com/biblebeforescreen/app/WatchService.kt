package com.biblebeforescreen.app
import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*

class WatchService : Service() {
    private val h = Handler(Looper.getMainLooper())
    private val guardPkgs = setOf("com.android.settings", "com.google.android.packageinstaller", "com.android.packageinstaller")
    private var current = ""; private var lastLock = 0L; private var wasDue = false; private var first = true; private var lastWarn = 0L
    private val loop = object : Runnable { override fun run() { try { tick() } catch (e: Exception) {}; h.postDelayed(this, 1000) } }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("guard", "BBS guard", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("remind", "Reading reminders", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel("warn", "Protection warnings", NotificationManager.IMPORTANCE_HIGH))
        if (i?.action == "norem") { Store.setNoRemind(this, true); nm.cancel(4) }
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "guard").setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle("Bible Before Screen is on guard")
            .setContentText("Streak: ${Store.streak(this)} days · tap to open")
            .setColor(0xFFC9973B.toInt()).setColorized(true).setOngoing(true).setContentIntent(pi).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
        h.removeCallbacks(loop); h.post(loop)
        return START_STICKY
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        val due = Store.isDue(this)
        if (due && !wasDue && Store.remind(this) && Store.onboarded(this)) remind()
        wasDue = due
        if (!Perms.core(this) && Store.onboarded(this) && !Store.noRemind(this) && now - lastWarn > 20 * 60000L) { lastWarn = now; warn() }
        if (!Perms.usage(this)) return
        val um = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val ev = um.queryEvents(now - if (first) 3600000L else 5000L, now); first = false
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) { ev.getNextEvent(e); if (e.eventType == 1) current = e.packageName }
        val guarded = current in Store.blocked(this) || (Store.strict(this) && current in guardPkgs)
        if (due && guarded && now - lastLock > 1500) {
            lastLock = now; val victim = current
            h.postDelayed({ if (victim in Store.blocked(this)) try { (getSystemService(ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(victim) } catch (x: Exception) {} }, 800)
            startActivity(Intent(this, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
    }

    private fun warn() {
        val miss = listOfNotNull(if (!Perms.usage(this)) "Usage access" else null, if (!Perms.overlay(this)) "Display over other apps" else null).joinToString(" and ")
        val open = PendingIntent.getActivity(this, 5, Intent(this, MainActivity::class.java).putExtra("page", "perms"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val no = PendingIntent.getService(this, 6, Intent(this, WatchService::class.java).setAction("norem"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(this, "warn").setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("Your apps are NOT locked")
            .setContentText("$miss is turned off. Tap to turn it back on.")
            .setStyle(Notification.BigTextStyle().bigText("$miss is turned off, so Bible Before Screen cannot lock your apps. Tap Fix now — the steps are shown on screen."))
            .setColor(0xFFB3261E.toInt()).setColorized(true).setAutoCancel(true).setContentIntent(open)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_manage, "Fix now", open).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Don't remind me again", no).build()).build()
        getSystemService(NotificationManager::class.java).notify(4, n)
    }
    private fun remind() {
        val pi = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "remind").setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle("Time to read")
            .setContentText("Your apps are now locked. Read ${Store.chapters(this)} chapter(s) to unlock them.")
            .setStyle(Notification.BigTextStyle().bigText("Your reading time has arrived. Open a locked app or tap here, read ${Store.chapters(this)} chapter(s) of ${Bible.planRef(Store.plan(this))} onward, and your apps open again."))
            .setColor(0xFFC9973B.toInt()).setColorized(true).setAutoCancel(true).setContentIntent(pi).build()
        getSystemService(NotificationManager::class.java).notify(2, n)
    }
    override fun onTaskRemoved(r: Intent?) { startForegroundService(Intent(this, WatchService::class.java)) }
    override fun onBind(i: Intent?): IBinder? = null
}

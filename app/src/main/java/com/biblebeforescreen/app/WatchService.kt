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
    private var current = ""; private var lastLock = 0L; private var wasDue = false; private var first = true
    private val loop = object : Runnable { override fun run() { try { tick() } catch (e: Exception) {}; h.postDelayed(this, 1000) } }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        val ch = "guard"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(ch, "BBS guard", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("remind", "Reading reminders", NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, ch).setSmallIcon(android.R.drawable.ic_menu_agenda).setContentTitle("📖 Bible Before Screen is on guard")
            .setContentText("Streak: ${Store.streak(this)} days · Next lock when your reading time hits")
            .setColor(0xFFC9973B.toInt()).setColorized(true).setOngoing(true).setContentIntent(pi).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
        h.removeCallbacks(loop); h.post(loop)
        return START_STICKY
    }

    private fun tick() {
        val due = Store.isDue(this)
        if (due && !wasDue) remind()
        wasDue = due
        if (!Perms.usage(this)) return
        val um = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val ev = um.queryEvents(now - if (first) 3600000L else 5000L, now); first = false
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) { ev.getNextEvent(e); if (e.eventType == 1) current = e.packageName }   // 1 = activity resumed
        val guarded = current in Store.blocked(this) || (Store.strict(this) && current in guardPkgs)
        if (due && guarded && now - lastLock > 1500) {
            lastLock = now; val victim = current
            h.postDelayed({ if (victim in Store.blocked(this)) try { (getSystemService(ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(victim) } catch (e: Exception) {} }, 800)
            startActivity(Intent(this, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
    }

    private fun remind() {
        val pi = PendingIntent.getActivity(this, 1, Intent(this, LockActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "remind").setSmallIcon(android.R.drawable.ic_menu_agenda).setContentTitle("📖 BBS · Time to read")
            .setContentText("Your apps are about to lock. Take a few minutes with the Word.")
            .setStyle(Notification.BigTextStyle().bigText("Your reading time has arrived. Open Bible Before Screen, read today's passage, and your apps stay free."))
            .setColor(0xFFC9973B.toInt()).setColorized(true).setAutoCancel(true).setContentIntent(pi).build()
        getSystemService(NotificationManager::class.java).notify(2, n)
    }
    override fun onTaskRemoved(r: Intent?) { startForegroundService(Intent(this, WatchService::class.java)) }
    override fun onBind(i: Intent?): IBinder? = null
}

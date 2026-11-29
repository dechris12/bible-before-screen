package com.biblebeforescreen.app
import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import java.util.Calendar

object Perms {
    fun usage(c: Context): Boolean {
        val a = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        return a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
    }
    fun overlay(c: Context) = Settings.canDrawOverlays(c)
    fun battery(c: Context) = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName)
    fun notif(c: Context) = Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    fun mic(c: Context) = c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    fun a11y(c: Context) = (Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains(c.packageName)
    fun admin(c: Context) = (c.getSystemService(Context.DEVICE_POLICY_SERVICE) as android.app.admin.DevicePolicyManager).isAdminActive(android.content.ComponentName(c, AdminReceiver::class.java))
    fun core(c: Context) = usage(c) && overlay(c)

    private fun dayStart(back: Int) = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -back); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
    private fun hours(c: Context, from: Long): Float {
        if (!usage(c)) return 0f
        val um = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val ms = um.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, from, System.currentTimeMillis()).sumOf { it.totalTimeInForeground }
        return ms / 3600000f
    }
    fun screenToday(c: Context) = hours(c, dayStart(0))
    fun screenAvg(c: Context) = hours(c, dayStart(7)) / 7f
}

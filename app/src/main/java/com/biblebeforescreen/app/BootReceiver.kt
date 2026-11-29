package com.biblebeforescreen.app
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (Perms.core(c)) try { c.startForegroundService(Intent(c, WatchService::class.java)) } catch (e: Exception) {} }
}

package com.biblebeforescreen.app
import android.Manifest
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

class PermInfo(val id: String, val icon: ImageVector, val title: String, val why: String, val steps: List<String>, val btn: String,
               val granted: ((Context) -> Boolean)?, val optional: Boolean = false, val open: (Activity) -> Unit)

private fun go(a: Activity, i: Intent, fb: Intent? = null) { try { a.startActivity(i) } catch (e: Exception) { try { if (fb != null) a.startActivity(fb) } catch (e2: Exception) {} } }

fun permList(): List<PermInfo> {
    val l = mutableListOf<PermInfo>()
    if (BuildConfig.DIRECT) l += PermInfo("restricted", Icons.Filled.Shield, "Allow restricted settings",
        "This app was installed from outside Google Play, so Android blocks some switches until you allow it once. If you skip this, 'Usage access' can look greyed out and won't turn on.",
        listOf("Tap the button below to open this app's info page.", "Tap the three dots (⋮) in the top-right corner.", "Tap 'Allow restricted settings' and confirm with your PIN or fingerprint.", "No three dots? Then it's already allowed — just continue."),
        "Open App info", null) { a -> go(a, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.packageName}"))) }
    l += PermInfo("usage", Icons.Filled.BarChart, "Usage access",
        "This lets the app know which app is open, so it can lock the ones you chose. It also shows your real screen time. This is the main permission — nothing locks without it.",
        listOf("Tap 'Open Usage access' below.", "Find 'Bible BS' in the list and tap it.", "Turn the switch ON ('Permit usage access').", "Press the Back button to return here."),
        "Open Usage access", { Perms.usage(it) }) { a -> go(a, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${a.packageName}")), Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
    l += PermInfo("overlay", Icons.Filled.Layers, "Display over other apps",
        "This lets the 'Read to unlock' screen cover a locked app (like TikTok) the moment it's time to read.",
        listOf("Tap 'Open settings' below.", "Turn ON 'Allow display over other apps' for Bible BS.", "Press Back to return here."),
        "Open settings", { Perms.overlay(it) }) { a -> go(a, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${a.packageName}"))) }
    l += PermInfo("battery", Icons.Filled.BatteryChargingFull, "No battery restrictions",
        "Phones love to shut apps down to save battery. This keeps Bible Before Screen running after you close it or restart your phone.",
        listOf("Tap 'Allow' below, then tap 'Allow' on the pop-up.", "If no pop-up appears: Settings → Apps → Bible BS → Battery → choose 'Unrestricted'.", "On Xiaomi, Oppo, Vivo, Samsung: also turn on 'Autostart' for this app in the phone's own security or battery settings."),
        "Allow", { Perms.battery(it) }) { a -> go(a, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${a.packageName}")), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    l += PermInfo("notif", Icons.Filled.Notifications, "Notifications",
        "For your reading reminders, the audio Bible controls, and a serious warning if protection ever turns off.",
        listOf("Tap 'Allow notifications' below.", "On the pop-up, tap 'Allow'.", "No pop-up? Settings → Apps → Bible BS → Notifications → turn ON."),
        "Allow notifications", { Perms.notif(it) }) { a -> a.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) }
    l += PermInfo("mic", Icons.Filled.Mic, "Microphone",
        "Only used when you tap the mic to speak a note or record an audio note. Never listens in the background.",
        listOf("Tap 'Allow microphone' below.", "On the pop-up, tap 'While using the app'.", "No pop-up? Settings → Apps → Bible BS → Permissions → Microphone → Allow."),
        "Allow microphone", { Perms.mic(it) }) { a -> a.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2) }
    if (BuildConfig.DIRECT) {
        l += PermInfo("a11y", Icons.Filled.Accessibility, "Instant lock (Accessibility)",
            "Optional. Makes the lock react instantly when a locked app opens. It never reads your screen, messages or passwords.",
            listOf("Tap 'Open Accessibility' below.", "Tap 'Installed apps' or 'Downloaded apps'.", "Tap 'Bible BS', turn it ON, and confirm.", "If it's greyed out, do the 'Allow restricted settings' step first."),
            "Open Accessibility", { Perms.a11y(it) }, true) { a -> go(a, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        l += PermInfo("admin", Icons.Filled.AdminPanelSettings, "Uninstall protection",
            "Optional. Stops the app from being removed while it's time to read. You can switch it off whenever you're not locked.",
            listOf("Tap 'Turn on' below.", "Read the Android screen and tap 'Activate this device admin app'.", "To remove it later: Settings → Security → Device admin apps → Bible BS → Deactivate (only possible when you are not locked)."),
            "Turn on", { Perms.admin(it) }, true) { a -> go(a, Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ComponentName(a, AdminReceiver::class.java))) }
    }
    return l
}

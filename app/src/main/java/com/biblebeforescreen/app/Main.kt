package com.biblebeforescreen.app
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    lateinit var tts: TextToSpeech
    var ttsReady by mutableStateOf(false)
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        tts = TextToSpeech(this) { ttsReady = it == TextToSpeech.SUCCESS }
        setContent { BbsTheme { Root() } }
    }
    override fun onResume() {
        super.onResume(); Ticker.v++
        if (Store.onboarded(this)) try { startForegroundService(Intent(this, WatchService::class.java)) } catch (e: Exception) {}
    }
    override fun onDestroy() { tts.shutdown(); NotePlayer.stop(); super.onDestroy() }
}

@Composable fun Root() {
    val act = LocalContext.current as MainActivity
    var ob by remember { mutableStateOf(Store.onboarded(act)) }
    if (!ob) { Onboarding { ob = true }; return }
    var tab by remember { mutableIntStateOf(if (act.intent.getStringExtra("page") != null) 3 else 0) }
    var spage by remember { mutableStateOf(act.intent.getStringExtra("page")) }
    var jump by remember { mutableStateOf(Store.pos(act) to 0) }
    BackHandler(tab != 0 && spage == null) { tab = 0 }
    LaunchedEffect(Nav.toNotes) { if (Nav.toNotes) { tab = 2; spage = null; Nav.toNotes = false } }
    val tabs = listOf("Home" to Icons.Filled.Home, "Bible" to Icons.Filled.MenuBook, "Notes" to Icons.Filled.EditNote, "Settings" to Icons.Filled.Settings)
    Scaffold(containerColor = Paper, bottomBar = {
        NavigationBar(containerColor = Ink) {
            tabs.forEachIndexed { i, t -> NavigationBarItem(tab == i, { tab = i; if (i != 3) spage = null }, icon = { Icon(t.second, t.first) }, label = { Text(t.first) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Ink, selectedTextColor = Gold, indicatorColor = Gold, unselectedIconColor = Paper.copy(.75f), unselectedTextColor = Paper.copy(.75f))) }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(onRead = { jump = Store.plan(act) to jump.second + 1; tab = 1 }, onFix = { spage = "perms"; tab = 3 })
                1 -> BibleScreen(jump.first, jump.second)
                2 -> NotesScreen()
                else -> SettingsScreen(spage) { spage = it }
            }
        }
    }
}

@Composable fun HomeScreen(onRead: () -> Unit, onFix: () -> Unit) {
    val act = LocalContext.current as MainActivity; val t = Ticker.v
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var hideWarn by remember { mutableStateOf(Store.noRemind(act)) }
    var upd by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var umsg by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { upd = withContext(Dispatchers.IO) { Updater.latestNewer(act) }; while (true) { delay(15000); now = System.currentTimeMillis() } }
    val core = Perms.core(act)
    val next = remember(now, t) { Store.nextLock(act) }
    val miss = listOfNotNull(if (!Perms.usage(act)) "Usage access" else null, if (!Perms.overlay(act)) "Display over other apps" else null).joinToString(" and ")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), "Bible Before Screen", Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)))
            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Bible Before Screen", fontSize = 21.sp); Text("Bible first. Then your screen.", fontSize = 13.sp, color = Ink.copy(.7f)) }
            Surface(shape = RoundedCornerShape(50), color = Ink) { Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Ico(Icons.Filled.LocalFireDepartment, Gold, 18.dp); Spacer(Modifier.width(4.dp)); Text("${Store.streak(act)}", color = Paper, fontSize = 15.sp) } } } }
        if (!core && !hideWarn) item { Panel(color = Color(0xFFFDE7E4)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Filled.Warning, Bad, 28.dp); Spacer(Modifier.width(10.dp)); Text("Protection is OFF", fontSize = 19.sp, color = Bad) }
            Spacer(Modifier.height(6.dp))
            Text("$miss is turned off, so your apps are NOT being locked. Tap Fix now — we'll show you exactly where to tap.", fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(10.dp)); BigButton("Fix now", Icons.Filled.Settings) { onFix() }
            TextButton({ Store.setNoRemind(act, true); hideWarn = true }) { Text("Don't remind me again", color = Ink) } } }
        item { Panel { Row(verticalAlignment = Alignment.CenterVertically) {
            Ico(if (core) Icons.Filled.Shield else Icons.Filled.Warning, if (core) Good else Bad, 30.dp); Spacer(Modifier.width(12.dp))
            Column { Text(if (core) "Protection is ON" else "Protection is OFF", fontSize = 18.sp, color = if (core) Good else Bad)
                Text(when { next == 0L -> "Locked now — read to unlock your apps"; next < 0L -> "No lock scheduled — set one in Settings"
                    else -> { val m = ((next - now) / 60000).toInt().coerceAtLeast(1); "Next lock in " + (if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min") } }, fontSize = 14.sp, color = Ink.copy(.8f))
                Text("${Store.blocked(act).size} apps are locked · every ${Store.gap(act)} h · ${Store.chapters(act)} chapter(s) to unlock", fontSize = 12.sp, color = Ink.copy(.65f)) } } } }
        item { Panel(color = Ink) {
            Text("Your next reading", color = Gold, fontSize = 14.sp)
            Text(Bible.planRef(Store.plan(act)), color = Paper, fontSize = 30.sp)
            Text("Chapter ${Store.plan(act) + 1} of ${Bible.flat.size} · reads straight through the Bible", color = Paper.copy(.75f), fontSize = 12.sp)
            Spacer(Modifier.height(12.dp)); BigButton("Read now", Icons.Filled.MenuBook) { onRead() }
            Spacer(Modifier.height(8.dp))
            OutlinedButton({ AudioService.start(act, Store.plan(act), Store.tr(act)) }, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper)) { Ico(Icons.Filled.VolumeUp, Paper, 20.dp); Spacer(Modifier.width(8.dp)); Text("Listen instead") } } }
        if (Perms.usage(act)) item { Panel { Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Filled.Smartphone); Spacer(Modifier.width(12.dp))
            val t0 = remember(t) { Perms.screenToday(act) }; Text("Screen time today: ${"%.1f".format(t0)} h", fontSize = 15.sp) } } }
        upd?.let { u -> item { Panel(color = Gold) {
            Text("Update available", fontSize = 17.sp, color = Color.Black); if (umsg.isNotBlank()) Text(umsg, color = Color.Black)
            Spacer(Modifier.height(8.dp))
            Button({ if (!act.packageManager.canRequestPackageInstalls()) act.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}")))
                else scope.launch { umsg = "Downloading…"; val f = withContext(Dispatchers.IO) { Updater.download(act, u.second) }; if (f != null) Updater.install(act, f) else umsg = "Download failed — try again." } },
                colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) { Text("Update now") } } } }
        if (!BuildConfig.DIRECT) item { Panel(color = Gold) {
            Text("Get the full, stronger version", fontSize = 17.sp, color = Color.Black)
            Text("The version on our official website adds uninstall protection, an instant lock and in-app updates. Store builds are limited by store rules.", fontSize = 13.sp, color = Color.Black)
            Spacer(Modifier.height(8.dp))
            Button({ act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.GH_REPO}/releases/latest"))) }, colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper)) { Text("Visit official site") } } }
    }
}

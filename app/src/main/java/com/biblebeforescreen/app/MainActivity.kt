package com.biblebeforescreen.app
import android.Manifest
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

val Gold = Color(0xFFC9973B); val Ink = Color(0xFF1B1209); val Paper = Color(0xFFF5E9CF)

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)
    private var draft by mutableStateOf("")
    private lateinit var tts: TextToSpeech
    private var player: MediaPlayer? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts.language = Locale.US }
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Gold, onPrimary = Color.Black)) { Surface(Modifier.fillMaxSize(), color = Paper) { Root() } } }
    }
    override fun onResume() { super.onResume(); tick++; if (Perms.core(this)) try { startForegroundService(Intent(this, WatchService::class.java)) } catch (e: Exception) {} }
    override fun onDestroy() { tts.shutdown(); player?.release(); super.onDestroy() }

    private fun explain(title: String, msg: String, go: () -> Unit) =
        AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("Allow") { _, _ -> go() }.setNegativeButton("Not now", null).show()
    private fun speak(t: String) { tts.stop(); t.chunked(3500).forEachIndexed { i, s -> tts.speak(s, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "c$i") } }

    @Composable fun Root() {
        val ctx = this@MainActivity
        var ob by remember { mutableStateOf(Store.onboarded(ctx)) }
        if (!ob) { Onboarding { ob = true }; return }
        var tab by remember { mutableIntStateOf(0) }
        val tabs = listOf("🏠" to "Home", "📖" to "Bible", "📝" to "Notes", "🔒" to "Lock")
        Scaffold(containerColor = Paper, bottomBar = { NavigationBar(containerColor = Ink) {
            tabs.forEachIndexed { i, t -> NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(t.first, fontSize = 20.sp) },
                label = { Text(t.second, color = Paper) }, colors = NavigationBarItemDefaults.colors(indicatorColor = Gold)) } } }) { pad ->
            Box(Modifier.padding(pad)) { when (tab) { 0 -> Home(); 1 -> BibleTab(); 2 -> NotesTab(); else -> LockTab() } }
        }
    }

    @Composable fun Onboarding(done: () -> Unit) {
        val ctx = this@MainActivity
        var days by remember { mutableIntStateOf(2) }
        var hrs by remember { mutableFloatStateOf(Perms.screenAvg(ctx).let { if (it > 0f) it.coerceIn(1f, 14f) else 5f }) }
        var agree by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo), "Bible Before Screen", Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                Spacer(Modifier.width(12.dp)); Text("Bible Before Screen", fontSize = 24.sp, color = Ink) }
            Text("Let's set this up for you", fontSize = 20.sp, color = Ink)
            Text("How many days a week do you read the Bible now?", color = Ink)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..7).forEach { d -> FilterChip(selected = days == d, onClick = { days = d }, label = { Text("$d") }) } }
            Text("Hours on your phone each day: ${"%.1f".format(hrs)}", color = Ink)
            Slider(value = hrs, onValueChange = { hrs = it }, valueRange = 1f..14f)
            Card(colors = CardDefaults.cardColors(containerColor = Ink)) { Text("At this pace you'll spend about ${"%.1f".format(hrs * 10f / 24f)} years of the next 10 on your screen. We'll set the right balance for you.", color = Gold, modifier = Modifier.padding(16.dp)) }
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(16.dp)) {
                Text("Before we start — what this app does", color = Ink, fontSize = 16.sp)
                Text("To lock the apps you choose until you read, Bible Before Screen asks for: Usage access (to know which app is open), Display over other apps (to show the reading screen), Microphone (voice notes), and Notifications. Everything stays on your phone. We never read your messages, passwords or screen content, and nothing is sold or shared.", fontSize = 13.sp, color = Ink.copy(.8f)) } }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = agree, onCheckedChange = { agree = it }); Text("I understand and agree", color = Ink) }
            Button(enabled = agree, modifier = Modifier.fillMaxWidth().height(54.dp), onClick = {
                Store.setSlots(ctx, if (hrs < 3f) listOf(480) else if (hrs < 6f) listOf(480, 1260) else listOf(480, 780, 1260))
                Store.setReadSeconds(ctx, (60 + hrs * 10).toInt())
                val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                Store.setBlocked(ctx, packageManager.queryIntentActivities(i, 0).filter { it.activityInfo.applicationInfo.category in listOf(0, 2, 4) }
                    .map { it.activityInfo.packageName }.filter { it != packageName }.toSet())
                Store.setOnboarded(ctx); done() }) { Text("Set it up for me") }
        }
    }

    @Composable fun Perm(title: String, why: String, ok: Boolean, go: () -> Unit) {
        Card(colors = CardDefaults.cardColors(containerColor = if (ok) Color(0xFFDDEBC9) else Color.White)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(title, color = Ink, fontSize = 16.sp); Text(why, fontSize = 12.sp, color = Ink.copy(.7f)) }
                if (ok) Text("✓ On", color = Color(0xFF2E7D32)) else Button(onClick = { explain(title, why, go) }) { Text("Grant") }
            }
        }
    }

    // ---------------- HOME ----------------
    @Composable fun Home() {
        val ctx = this@MainActivity; val t = tick
        val today = remember(t) { Perms.screenToday(ctx) }; val avg = remember(t) { Perms.screenAvg(ctx) }
        var hours by remember(avg) { mutableFloatStateOf(if (avg > 0f) avg.coerceIn(1f, 14f) else 5f) }
        val years = hours * 10f / 24f
        var upd by remember { mutableStateOf<Pair<Int, String>?>(null) }
        var umsg by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        LaunchedEffect(Unit) { upd = withContext(Dispatchers.IO) { Updater.latestNewer(ctx) } }
        val goal = 30 // suggested minutes of reading per day
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo), "Bible Before Screen", Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)))
                Spacer(Modifier.width(12.dp))
                Column { Text("Bible Before Screen", fontSize = 24.sp, color = Ink); Text("Bible first. Then your screen.", color = Ink.copy(.7f)) } } }
            item { upd?.let { u -> Card(colors = CardDefaults.cardColors(containerColor = Gold)) { Column(Modifier.padding(14.dp)) {
                Text("⬆ Update available (build ${u.first})", color = Color.Black, fontSize = 16.sp)
                if (umsg.isNotBlank()) Text(umsg, color = Color.Black)
                Button(colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper), onClick = {
                    if (!packageManager.canRequestPackageInstalls()) startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                    else scope.launch { umsg = "Downloading…"; val f = withContext(Dispatchers.IO) { Updater.download(ctx, u.second) }
                        if (f != null) Updater.install(ctx, f) else umsg = "Download failed — try again." } }) { Text("Update now") } } } } }
            if (!BuildConfig.DIRECT) item { Card(colors = CardDefaults.cardColors(containerColor = Gold)) { Column(Modifier.padding(14.dp)) {
                Text("⭐ Get the full, stronger version", color = Color.Black, fontSize = 16.sp)
                Text("The version on our official website adds uninstall protection, an instant lock and in-app updates. Store builds are limited by store rules.", color = Color.Black, fontSize = 12.sp)
                Button(colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Paper), onClick = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.GH_REPO}/releases/latest"))) }) { Text("Visit official site") } } } }
            item { Card(colors = CardDefaults.cardColors(containerColor = Ink)) { Column(Modifier.padding(18.dp)) {
                Text("🔥 ${Store.streak(ctx)}-day reading streak", color = Gold, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp))
                if (Perms.usage(ctx)) Text("Screen time today: ${"%.1f".format(today)} h · 7-day average: ${"%.1f".format(avg)} h", color = Paper)
                else Text("Grant Usage access to see your real screen time.", color = Paper)
                Slider(value = hours, onValueChange = { hours = it }, valueRange = 1f..14f)
                Text("At ${"%.1f".format(hours)} h/day, in 10 years you'll spend about ${"%.1f".format(years)} years of your life on your phone. Giving $goal minutes a day to Scripture adds up to ${"%.0f".format(goal * 365 * 10 / 60f)} hours of the Word.", color = Gold)
            } } }
            item { Text("Permissions — Bible Before Screen needs all of these to work", fontSize = 18.sp, color = Ink) }
            item { Perm("1 · Usage access", "Lets Bible Before Screen see which app is open and measure your screen time. This is what powers the lock.", Perms.usage(ctx)) { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }
            item { Perm("2 · Display over other apps", "Lets the full-screen 'Read to unlock' page appear on top of a locked app.", Perms.overlay(ctx)) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) } }
            item { Perm("3 · No battery restrictions", "Keeps Bible Before Screen running after you close it or restart your phone.", Perms.battery(ctx)) { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) } }
            item { Perm("4 · Notifications", "Shows your reading reminders and the 'on guard' status card.", Perms.notif(ctx)) { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) } }
            item { Perm("5 · Microphone", "For voice notes and speaking notes into text.", Perms.mic(ctx)) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2) } }
            if (BuildConfig.DIRECT) item { Perm("7 · Uninstall protection", "Keeps the app from being removed or its permissions switched off while it is time to read. Android will ask you to activate Bible Before Screen as a device administrator. You can turn this off any time you are not locked.", Perms.admin(ctx)) { startActivity(Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, android.content.ComponentName(ctx, AdminReceiver::class.java))) } }
            if (BuildConfig.DIRECT) item { Perm("6 · Accessibility (extra-fast lock)", "Optional. Makes the lock trigger instantly. It never reads your screen content.", Perms.a11y(ctx)) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
            item { Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(14.dp)) {
                Text("📖 Next reading: ${Bible.planRef(Store.plan(ctx))}", color = Ink, fontSize = 17.sp)
                Text("Chapter ${Store.plan(ctx) + 1} of ${Bible.flat.size} · one chapter each time you unlock", fontSize = 12.sp, color = Ink.copy(.7f)) } } }
            item { Text(if (Perms.core(ctx)) "✅ Guard is active — it keeps running after restart." else "⚠️ Grant 1 and 2 to turn the guard on.", color = Ink) }
            item { Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(14.dp)) {
                Text("About Bible Before Screen (BBS)", color = Ink, fontSize = 16.sp)
                Text("Version ${Updater.current(ctx)} · Your data stays on this phone. No ads, no trackers.", fontSize = 12.sp, color = Ink.copy(.7f))
                TextButton(onClick = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.GH_REPO}/blob/main/PRIVACY.md"))) }) { Text("Privacy policy", color = Gold) } } } }
        }
    }

    // ---------------- BIBLE ----------------
    @Composable fun BibleTab() {
        val ctx = this@MainActivity; val scope = rememberCoroutineScope()
        var tr by remember { mutableStateOf(Store.tr(ctx)) }
        var book by remember { mutableIntStateOf(Bible.books.indexOfFirst { it.first == "John" }) }
        var ch by remember { mutableIntStateOf(1) }
        var text by remember { mutableStateOf("") }
        var menu by remember { mutableStateOf(false) }
        var fs by remember { mutableIntStateOf(Store.font(ctx)) }
        LaunchedEffect(tr, book, ch) { text = "Loading…"; text = withContext(Dispatchers.IO) { Bible.fetch(ctx, "${Bible.books[book].first} $ch", tr) } }
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Bible.translations.forEach { (k, n) -> FilterChip(selected = tr == k, onClick = { tr = k; Store.setTr(ctx, k) }, label = { Text(n) }) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box { TextButton(onClick = { menu = true }) { Text("${Bible.books[book].first} ▾", color = Ink, fontSize = 18.sp) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        Bible.books.forEachIndexed { i, b -> DropdownMenuItem(text = { Text(b.first) }, onClick = { book = i; ch = 1; menu = false }) } } }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { if (ch > 1) ch-- }) { Text("◀", color = Ink) }
                Text("Ch $ch/${Bible.books[book].second}", color = Ink)
                TextButton(onClick = { if (ch < Bible.books[book].second) ch++ }) { Text("▶", color = Ink) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { speak(text) }) { Text("🔊 Listen") }
                OutlinedButton(onClick = { tts.stop() }) { Text("⏹ Stop", color = Ink) }
                OutlinedButton(onClick = { draft = "${Bible.books[book].first} $ch ($tr)\n"; Toast.makeText(ctx, "Reference added to a new note", Toast.LENGTH_SHORT).show() }) { Text("📝 Note this", color = Ink) }
                OutlinedButton(onClick = { scope.launch(Dispatchers.IO) { val n = Bible.books[book]; for (c in 1..n.second) Bible.fetch(ctx, "${n.first} $c", tr)
                    withContext(Dispatchers.Main) { Toast.makeText(ctx, "${n.first} saved for offline", Toast.LENGTH_SHORT).show() } } }) { Text("⬇ Save book offline", color = Ink) }
                OutlinedButton(onClick = { fs = (fs - 1).coerceAtLeast(14); Store.setFont(ctx, fs) }) { Text("A−", color = Ink) }
                OutlinedButton(onClick = { fs = (fs + 1).coerceAtMost(30); Store.setFont(ctx, fs) }) { Text("A＋", color = Ink) }
                OutlinedButton(onClick = { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text + "\n\n— Bible Before Screen"), "Share")) }) { Text("📤 Share", color = Ink) }
                OutlinedButton(onClick = { try { startActivity(Intent("com.android.settings.TTS_SETTINGS")) } catch (e: Exception) {} }) { Text("🎙 Better voice", color = Ink) }
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Text(text, fontSize = fs.sp, lineHeight = (fs * 1.6f).sp, color = Ink) }
        }
    }

    // ---------------- NOTES ----------------
    @Composable fun NotesTab() {
        val ctx = this@MainActivity
        var list by remember { mutableStateOf(Store.notes(ctx)) }
        var title by remember { mutableStateOf("") }
        var recPath by remember { mutableStateOf<String?>(null) }
        var rec by remember { mutableStateOf<MediaRecorder?>(null) }
        val dictate = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val s = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull(); if (s != null) draft = (draft + " " + s).trim() }
        fun needMic(): Boolean { if (Perms.mic(ctx)) return false; requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2); return true }
        fun play(path: String) { player?.release(); player = MediaPlayer().apply { setDataSource(path); prepare(); start() } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("📝 Notes", fontSize = 26.sp, color = Ink) }
            item { OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth()) }
            item { OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("What is God saying to you?") }, modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp)) }
            item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { if (!needMic()) dictate.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)) }) { Text("🎤 Speak to text") }
                Button(onClick = {
                    if (rec == null) { if (!needMic()) { val f = File(filesDir, "note_${System.currentTimeMillis()}.m4a")
                        val m = MediaRecorder(); m.setAudioSource(MediaRecorder.AudioSource.MIC); m.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                        m.setAudioEncoder(MediaRecorder.AudioEncoder.AAC); m.setOutputFile(f.path); m.prepare(); m.start(); rec = m; recPath = f.path } }
                    else { try { rec?.stop() } catch (e: Exception) {}; rec?.release(); rec = null }
                }) { Text(if (rec == null) "🔴 Record audio" else "⏹ Stop recording") }
                if (recPath != null && rec == null) OutlinedButton(onClick = { play(recPath!!) }) { Text("▶ Play", color = Ink) }
            } }
            item { Button(modifier = Modifier.fillMaxWidth(), onClick = {
                if (draft.isNotBlank() || recPath != null) { list = listOf(Note(System.currentTimeMillis(), title.ifBlank { "Untitled" }, draft, recPath)) + list
                    Store.saveNotes(ctx, list); draft = ""; title = ""; recPath = null } }) { Text("Save note") } }
            items(list) { n -> Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(14.dp)) {
                Text(n.title, fontSize = 17.sp, color = Ink); if (n.text.isNotBlank()) Text(n.text, color = Ink.copy(.8f))
                Row { if (n.audio != null) TextButton(onClick = { play(n.audio) }) { Text("▶ Audio note", color = Gold) }
                    TextButton(onClick = { list = list.filter { it.id != n.id }; Store.saveNotes(ctx, list); n.audio?.let { File(it).delete() } }) { Text("Delete", color = Color(0xFFB3261E)) } }
            } } }
        }
    }

    // ---------------- LOCK SETTINGS ----------------
    @Composable fun LockTab() {
        val ctx = this@MainActivity
        var picked by remember { mutableStateOf(Store.blocked(ctx)) }
        var slots by remember { mutableStateOf(Store.slots(ctx)) }
        var secs by remember { mutableIntStateOf(Store.readSeconds(ctx)) }
        var filter by remember { mutableStateOf("All") }
        var strict by remember { mutableStateOf(Store.strict(ctx)) }
        val apps = remember {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(i, 0).map { Triple(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, it.activityInfo.applicationInfo.category) }
                .filter { it.second != packageName }.distinctBy { it.second }.sortedBy { it.first.lowercase() }
        }
        val cats = mapOf("Social" to listOf(4), "Games" to listOf(0), "Video/TV" to listOf(1, 2), "News/Work" to listOf(5, 7))
        val shown = apps.filter { filter == "All" || (filter == "Other" && cats.values.none { v -> it.third in v }) || (cats[filter]?.contains(it.third) == true) }
        if (strict && Store.isDue(ctx)) {
            Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
                Text("🔒 Settings are locked", fontSize = 26.sp, color = Ink)
                Text("Strict mode is on. Read today's passage first — then you can change your settings.", color = Ink.copy(.7f)) }
            return
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("🔒 Lock settings", fontSize = 26.sp, color = Ink) }
            item { Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Strict mode", color = Ink, fontSize = 17.sp)
                    Text("No emergency unlock · must scroll to the end · Settings and uninstall locked while it's time to read", fontSize = 12.sp, color = Ink.copy(.7f)) }
                Switch(checked = strict, onCheckedChange = { strict = it; Store.setStrict(ctx, it) }) } }
            item { Text("Reading times (tap to remove)", color = Ink) }
            item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                slots.forEach { s -> FilterChip(selected = true, onClick = { if (slots.size > 1) { slots = slots - s; Store.setSlots(ctx, slots) } }, label = { Text("%02d:%02d ✕".format(s / 60, s % 60)) }) }
                AssistChip(onClick = { TimePickerDialog(ctx, { _, h, m -> slots = (slots + (h * 60 + m)).distinct().sorted(); Store.setSlots(ctx, slots) }, 8, 0, false).show() }, label = { Text("＋ Add time") })
            } }
            item { Text("Reading countdown before unlock: $secs s", color = Ink); Slider(value = secs.toFloat(), onValueChange = { secs = it.toInt() }, onValueChangeFinished = { Store.setReadSeconds(ctx, secs) }, valueRange = (if (strict) 60f else 15f)..900f) }
            item { Text("Apps to lock (${picked.size} selected)", fontSize = 18.sp, color = Ink) }
            item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("All", "Social", "Games", "Video/TV", "News/Work", "Other").forEach { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f) }) } } }
            item { Row { TextButton(onClick = { picked = picked + shown.map { it.second }; Store.setBlocked(ctx, picked) }) { Text("Select all shown", color = Gold) }
                TextButton(onClick = { picked = picked - shown.map { it.second }.toSet(); Store.setBlocked(ctx, picked) }) { Text("Clear shown", color = Gold) } } }
            items(shown) { (name, pkg, _) -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = pkg in picked, onCheckedChange = { picked = if (it) picked + pkg else picked - pkg; Store.setBlocked(ctx, picked) })
                Text(name, color = Ink) } }
        }
    }
}

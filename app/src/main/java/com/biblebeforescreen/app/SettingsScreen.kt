package com.biblebeforescreen.app
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable fun MenuRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Panel(Modifier.clickable { onClick() }) { Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(12.dp), color = Ink) { Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Ico(icon, Gold) } }
        Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Text(title, fontSize = 17.sp); Text(sub, fontSize = 12.sp, color = Ink.copy(.7f)) }
        Ico(Icons.Filled.ChevronRight, Ink.copy(.5f)) } }
}

@Composable fun SettingsScreen(page: String?, setPage: (String?) -> Unit) {
    val act = LocalContext.current as MainActivity; val t = Ticker.v
    BackHandler(page != null) { setPage(null) }
    val locked = Store.strict(act) && Store.isDue(act) && Perms.core(act) && page != "perms" && page != "about"
    Column(Modifier.fillMaxSize()) {
        if (page != null) Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ setPage(null) }) { Ico(Icons.Filled.ArrowBack) }
            Text(mapOf("lock" to "Lock rules", "apps" to "Apps to lock", "perms" to "Permissions", "bible" to "Bible & offline", "voice" to "Voice & audio", "remind" to "Reminders", "about" to "About")[page] ?: "", fontSize = 21.sp) }
        if (locked) { Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
            Ico(Icons.Filled.Lock, Gold, 48.dp); Spacer(Modifier.height(10.dp)); Text("Settings are locked", fontSize = 26.sp)
            Text("Strict mode is on. Read first, then you can change your settings. You can still check Permissions and About.", color = Ink.copy(.75f))
            Spacer(Modifier.height(14.dp)); BigButton("Read now", Icons.Filled.MenuBook) { act.startActivity(Intent(act, LockActivity::class.java)) }
            Spacer(Modifier.height(8.dp)); GhostButton("Permissions", Icons.Filled.Security) { setPage("perms") } }; return@Column }
        when (page) {
            null -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text("Settings", fontSize = 28.sp) }
                item { MenuRow(Icons.Filled.Lock, "Lock rules", "How often apps lock, chapters to read, set times, strict mode") { setPage("lock") } }
                item { MenuRow(Icons.Filled.Apps, "Apps to lock", "${Store.blocked(act).size} apps selected") { setPage("apps") } }
                item { MenuRow(Icons.Filled.Security, "Permissions", "Turn on what the app needs — with step-by-step help") { setPage("perms") } }
                item { MenuRow(Icons.Filled.MenuBook, "Bible & offline", "Download Bibles to read with no internet") { setPage("bible") } }
                item { MenuRow(Icons.Filled.RecordVoiceOver, "Voice & audio", "Choose a voice and speed for the audio Bible") { setPage("voice") } }
                item { MenuRow(Icons.Filled.Notifications, "Reminders", "Reading reminders and warnings") { setPage("remind") } }
                item { MenuRow(Icons.Filled.Info, "About", "Version, privacy and credits") { setPage("about") } }
            }
            "lock" -> LockRules()
            "apps" -> { var picked by remember { mutableStateOf(Store.blocked(act)) }
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) { Text("Only the apps you tick are ever locked.", color = Ink.copy(.75f), fontSize = 14.sp)
                    AppPicker(picked, { picked = it; Store.setBlocked(act, it) }, Modifier.weight(1f)) } }
            "perms" -> PermsPage()
            "bible" -> BiblePage()
            "voice" -> VoicePage()
            "remind" -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                var r by remember { mutableStateOf(Store.remind(act)) }; var w by remember { mutableStateOf(!Store.noRemind(act)) }
                Panel { SwitchRow("Reading reminder", "A notification when your apps lock and it's time to read", r) { r = it; Store.setRemind(act, it) } }
                Panel { SwitchRow("Warn me if protection turns off", "A serious notification and warning card if a needed permission gets switched off", w) { w = it; Store.setNoRemind(act, !it) } } }
            else -> AboutPage()
        }
    }
}

@Composable fun LockRules() {
    val act = LocalContext.current as MainActivity
    var gap by remember { mutableIntStateOf(Store.gap(act)) }; var chs by remember { mutableIntStateOf(Store.chapters(act)) }; var secs by remember { mutableIntStateOf(Store.readSeconds(act)) }
    var slots by remember { mutableStateOf(Store.slots(act)) }; var strict by remember { mutableStateOf(Store.strict(act)) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Panel(color = Ink) { Text("How locking works", color = Gold, fontSize = 15.sp)
            Text(if (gap > 0) "Your chosen apps lock every $gap hour(s). To open them again you read $chs chapter(s). Then they stay open for another $gap hour(s)." else "The time gap is off. Your apps only lock at the set times below.", color = Paper, fontSize = 15.sp, lineHeight = 22.sp) } }
        item { Text("Lock every (gap between locks)", fontSize = 16.sp); Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 1, 2, 3, 4, 6, 8, 12, 24).forEach { g -> FilterChip(gap == g, { gap = g; Store.setGap(act, g) }, label = { Text(if (g == 0) "Off" else "$g h") }) } } }
        item { Text("Chapters to read each time", fontSize = 16.sp); Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..5).forEach { c -> FilterChip(chs == c, { chs = c; Store.setChapters(act, c) }, label = { Text("$c") }) } } }
        item { Text("Slowest you can finish a chapter: $secs seconds", fontSize = 16.sp)
            Text("Each chapter stays on screen at least this long so it can't be skipped.", fontSize = 12.sp, color = Ink.copy(.7f))
            Slider(secs.toFloat(), { secs = it.toInt() }, onValueChangeFinished = { Store.setReadSeconds(act, secs) }, valueRange = (if (strict) 30f else 10f)..300f, colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Gold)) }
        item { Text("Extra lock times (optional)", fontSize = 16.sp)
            Text("Your apps also lock at these times, besides the gap.", fontSize = 12.sp, color = Ink.copy(.7f)); Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.forEach { m -> FilterChip(true, { slots = slots - m; Store.setSlots(act, slots) }, label = { Text(fmtMin(m) + "  ✕") }) }
                AssistChip({ TimePickerDialog(act, { _, h, mi -> slots = (slots + (h * 60 + mi)).distinct().sorted(); Store.setSlots(act, slots) }, 8, 0, false).show() }, label = { Text("Add time") }, leadingIcon = { Ico(Icons.Filled.Add, size = 18.dp) }) } }
        item { Panel { SwitchRow("Strict mode", "No emergency unlock · scroll to the end of each chapter · Settings and uninstall locked while it's time to read", strict) { strict = it; Store.setStrict(act, it) } } }
    }
}

@Composable fun PermsPage() {
    val act = LocalContext.current as MainActivity; val t = Ticker.v
    val perms = remember { permList() }; var open by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Tap a permission to see how to turn it on. Phones differ, so we show each step.", fontSize = 14.sp, color = Ink.copy(.75f)) }
        items(perms, key = { it.id }) { p ->
            val ok = p.granted?.invoke(act)
            Panel(Modifier.clickable { open = if (open == p.id) null else p.id }) {
                Row(verticalAlignment = Alignment.CenterVertically) { Ico(p.icon, Ink, 28.dp); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Text(p.title + if (p.optional) " (optional)" else "", fontSize = 16.sp); if (ok != null) Text(if (ok) "Turned on" else "Not turned on", fontSize = 12.sp, color = if (ok) Good else Bad) }
                    Ico(if (ok == true) Icons.Filled.CheckCircle else if (ok == false) Icons.Filled.Warning else Icons.Filled.Info, if (ok == true) Good else if (ok == false) Bad else Ink) }
                AnimatedVisibility(open == p.id) { Column { Spacer(Modifier.height(8.dp)); Text(p.why, fontSize = 13.sp, lineHeight = 19.sp)
                    p.steps.forEachIndexed { i, s -> Text("${i + 1}. $s", fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp)) }
                    Spacer(Modifier.height(10.dp)); BigButton(p.btn, Icons.Filled.Settings) { p.open(act) } } } } }
    }
}

@Composable fun BiblePage() {
    val act = LocalContext.current as MainActivity; val scope = rememberCoroutineScope(); val t = Ticker.v
    var prog by remember { mutableStateOf(mapOf<String, Int>()) }; var fs by remember { mutableIntStateOf(Store.font(act)) }; var refresh by remember { mutableIntStateOf(0) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Panel(color = Ink) { Text("Read with no internet", color = Gold, fontSize = 15.sp)
            Text("KJV and Basic English are already inside the app. Other Bibles are about 4–5 MB each: download once, then they work offline forever.", color = Paper, fontSize = 14.sp, lineHeight = 20.sp) } }
        items(Bible.translations, key = { it.id }) { tr -> val have = remember(refresh, t) { Bible.available(act, tr.id) }; val pc = prog[tr.id]
            Panel { Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(tr.label, fontSize = 16.sp); Text(tr.lang + if (have) " · on this phone" else " · not downloaded", fontSize = 12.sp, color = if (have) Good else Ink.copy(.7f)) }
                if (pc != null) Text("$pc%", fontSize = 14.sp)
                else if (!have) Button({ prog = prog + (tr.id to 0); scope.launch(Dispatchers.IO) { val ok = Bible.download(act, tr.id) { p -> prog = prog + (tr.id to p) }
                    withContext(Dispatchers.Main) { prog = prog - tr.id; refresh++; if (!ok) Toast.makeText(act, "Download failed. Check your internet.", Toast.LENGTH_LONG).show() } } },
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Icon(Icons.Filled.Download, null); Spacer(Modifier.width(4.dp)); Text("Download") }
                else if (!tr.bundled) IconButton({ Bible.delete(act, tr.id); refresh++ }) { Ico(Icons.Filled.Delete, Bad) } else Ico(Icons.Filled.CheckCircle, Good) }
                if (pc != null) LinearProgressIndicator(progress = { pc / 100f }, Modifier.fillMaxWidth().padding(top = 8.dp), color = Gold) } }
        item { Text("Reading text size: $fs", fontSize = 16.sp); Slider(fs.toFloat(), { fs = it.toInt(); Store.setFont(act, fs) }, valueRange = 14f..32f, colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Gold)) }
    }
}

@Composable fun VoicePage() {
    val act = LocalContext.current as MainActivity
    var rate by remember { mutableFloatStateOf(Store.rate(act)) }; var sel by remember { mutableStateOf(Store.voice(act)) }
    val voices = remember(act.ttsReady) { try { if (act.ttsReady) act.tts.voices?.filter { it.locale.language == "en" }?.sortedBy { it.name } ?: emptyList() else emptyList() } catch (e: Exception) { emptyList() } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Panel(color = Ink) { Text("Audio Bible", color = Gold, fontSize = 15.sp)
            Text("Audio uses your phone's voice engine, so it works offline and keeps reading chapter after chapter. For the most natural voices, install Google's high-quality voices from your phone's voice settings.", color = Paper, fontSize = 14.sp, lineHeight = 20.sp) } }
        item { Text("Speed: ${"%.2f".format(rate)}×", fontSize = 16.sp); Slider(rate, { rate = it }, onValueChangeFinished = { Store.setRate(act, rate) }, valueRange = 0.6f..1.6f, colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Gold)) }
        item { GhostButton("Get more voices", Icons.Filled.Download) { try { act.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) } catch (e: Exception) { try { act.startActivity(Intent("com.android.settings.TTS_SETTINGS")) } catch (e2: Exception) {} } } }
        item { Text("Voices on this phone (tap to hear)", fontSize = 16.sp) }
        if (voices.isEmpty()) item { Text("No voices found yet. Tap 'Get more voices'.", color = Ink.copy(.7f)) }
        items(voices, key = { it.name }) { v -> Panel(Modifier.clickable { sel = v.name; Store.setVoice(act, v.name); act.tts.setVoice(v); act.tts.setSpeechRate(rate); act.tts.speak("The Lord is my shepherd; I shall not want.", TextToSpeech.QUEUE_FLUSH, null, "pv") }) {
            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(v.name, fontSize = 15.sp); Text(v.locale.displayName + if (v.isNetworkConnectionRequired) " · needs internet" else " · offline", fontSize = 12.sp, color = Ink.copy(.7f)) }
                if (sel == v.name) Ico(Icons.Filled.CheckCircle, Good) else Ico(Icons.Filled.PlayArrow) } } }
    }
}

@Composable fun AboutPage() {
    val act = LocalContext.current as MainActivity; val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Panel { Text("Bible Before Screen (BBS)", fontSize = 20.sp); Text("Version ${Updater.current(act)} · ${if (BuildConfig.DIRECT) "full version" else "store version"}", fontSize = 13.sp, color = Ink.copy(.7f))
            Spacer(Modifier.height(8.dp)); Text("Read God's Word first, then enjoy your phone. Your data stays on this phone. No ads, no trackers.", fontSize = 14.sp, lineHeight = 20.sp) } }
        item { GhostButton("Privacy policy", Icons.Filled.Policy) { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.GH_REPO}/blob/main/PRIVACY.md"))) } }
        if (BuildConfig.DIRECT) item { GhostButton("Check for updates", Icons.Filled.Update) { msg = "Checking…"; scope.launch { val u = withContext(Dispatchers.IO) { Updater.latestNewer(act) }
            if (u == null) msg = "You have the latest version." else { msg = "Downloading update…"; val f = withContext(Dispatchers.IO) { Updater.download(act, u.second) }
                if (!act.packageManager.canRequestPackageInstalls()) { msg = "Allow installs from this app, then try again."; act.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}"))) }
                else if (f != null) Updater.install(act, f) else msg = "Download failed." } } } }
        if (msg.isNotBlank()) item { Text(msg, color = Ink.copy(.8f)) }
        if (!BuildConfig.DIRECT) item { GhostButton("Get the full version (official site)", Icons.Filled.Star) { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/${BuildConfig.GH_REPO}/releases/latest"))) } }
        item { Panel { Text("Credits", fontSize = 16.sp); Text("Bible texts: King James Version and Bible in Basic English, plus other translations, from the open 'thiagobodruk/bible' project (CC BY-NC). Text is shown for personal reading and is not sold.", fontSize = 12.sp, lineHeight = 18.sp, color = Ink.copy(.75f)) } }
    }
}

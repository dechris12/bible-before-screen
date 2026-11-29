package com.biblebeforescreen.app
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import java.text.SimpleDateFormat
import java.util.*

class AppItem(val name: String, val pkg: String, val cat: Int, val ri: ResolveInfo)
private val hint = setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.instagram.android", "com.facebook.katana", "com.facebook.lite", "com.twitter.android",
    "com.snapchat.android", "com.google.android.youtube", "com.reddit.frontpage", "com.netflix.mediaclient", "com.pinterest", "com.instagram.barcelona", "com.facebook.orca")
fun isSuggested(a: AppItem) = a.pkg in hint || a.cat == ApplicationInfo.CATEGORY_GAME || a.cat == ApplicationInfo.CATEGORY_SOCIAL || a.cat == ApplicationInfo.CATEGORY_VIDEO

fun loadApps(ctx: Context): List<AppItem> {
    val pm = ctx.packageManager
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.activityInfo.applicationInfo.category, it) }
        .filter { it.pkg != ctx.packageName }.distinctBy { it.pkg }.sortedBy { it.name.lowercase() }
}

/** The app list used both in setup and in Settings. Must be given a bounded height (use weight). */
@Composable fun AppPicker(picked: Set<String>, onChange: (Set<String>) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current; val pm = ctx.packageManager
    val apps = remember { loadApps(ctx) }
    var q by remember { mutableStateOf("") }; var f by remember { mutableStateOf("All") }
    val cats = mapOf("Social" to listOf(4), "Games" to listOf(0), "Video & music" to listOf(1, 2), "News & work" to listOf(5, 7))
    val shown = apps.filter { a -> a.name.contains(q, true) && (f == "All" || (f == "Suggested" && isSuggested(a)) || (f == "Other" && cats.values.none { a.cat in it }) || cats[f]?.contains(a.cat) == true) }
    Column(modifier) {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search apps") }, leadingIcon = { Ico(Icons.Filled.Search) }, shape = RoundedCornerShape(14.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("All", "Suggested", "Social", "Games", "Video & music", "News & work", "Other").forEach { n -> FilterChip(f == n, { f = n }, label = { Text(n) }) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${picked.size} selected", Modifier.weight(1f), color = Ink.copy(.7f))
            TextButton({ onChange(picked + apps.filter { isSuggested(it) }.map { it.pkg }) }) { Text("Pick suggested", color = Ink) }
            TextButton({ onChange(picked + shown.map { it.pkg }) }) { Text("All shown", color = Ink) }
            TextButton({ onChange(picked - shown.map { it.pkg }.toSet()) }) { Text("Clear", color = Ink) }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                val bmp = remember(a.pkg) { try { a.ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() } catch (e: Exception) { null } }
                Row(Modifier.fillMaxWidth().clickable { onChange(if (a.pkg in picked) picked - a.pkg else picked + a.pkg) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (bmp != null) Image(bmp, null, Modifier.size(42.dp).clip(RoundedCornerShape(10.dp))) else Spacer(Modifier.size(42.dp))
                    Spacer(Modifier.width(12.dp)); Text(a.name, Modifier.weight(1f), fontSize = 16.sp)
                    Checkbox(a.pkg in picked, { onChange(if (it) picked + a.pkg else picked - a.pkg) }, colors = CheckboxDefaults.colors(checkedColor = Ink, checkmarkColor = Gold))
                }
            }
        }
    }
}

@Composable fun StatusChip(ok: Boolean) {
    Surface(shape = RoundedCornerShape(50), color = if (ok) Good.copy(.14f) else Bad.copy(.12f)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Ico(if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning, if (ok) Good else Bad, 18.dp); Spacer(Modifier.width(6.dp))
            Text(if (ok) "Turned on" else "Not turned on yet", color = if (ok) Good else Bad, fontSize = 13.sp) } }
}

@Composable fun HowTo(steps: List<String>) {
    Panel { Text("How to turn it on", fontSize = 16.sp)
        steps.forEachIndexed { i, s -> Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = CircleShape, color = Ink) { Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { Text("${i + 1}", color = Gold, fontSize = 12.sp) } }
            Spacer(Modifier.width(10.dp)); Text(s, fontSize = 14.sp, lineHeight = 20.sp) } } }
}

@Composable fun PermBody(p: PermInfo) {
    val act = LocalContext.current as ComponentActivity; val t = Ticker.v
    val ok = p.granted?.invoke(act)
    StepHeader(p.icon, p.title + if (p.optional) " (optional)" else "", p.why)
    if (ok != null) StatusChip(ok)
    HowTo(p.steps)
    BigButton(p.btn, Icons.Filled.Settings) { p.open(act) }
}

@Composable fun Onboarding(onDone: () -> Unit) {
    val act = LocalContext.current as ComponentActivity; val t = Ticker.v
    val perms = remember { permList() }
    val ids = remember { listOf("welcome", "habit", "screen", "gap", "chapters", "times", "apps", "strict", "consent") + perms.map { "p:" + it.id } + "start" }
    var step by remember { mutableIntStateOf(0) }
    var days by remember { mutableIntStateOf(2) }; var hrs by remember { mutableFloatStateOf(5f) }
    var gap by remember { mutableIntStateOf(3) }; var chs by remember { mutableIntStateOf(1) }; var secs by remember { mutableIntStateOf(60) }
    var slots by remember { mutableStateOf(listOf<Int>()) }; var picked by remember { mutableStateOf(setOf<String>()) }
    var strict by remember { mutableStateOf(true) }; var agree by remember { mutableStateOf(false) }
    val id = ids[step]
    BackHandler(step > 0) { step-- }
    fun finish(startNow: Boolean) {
        Store.setGap(act, gap); Store.setChapters(act, chs); Store.setReadSeconds(act, secs); Store.setSlots(act, slots); Store.setBlocked(act, picked); Store.setStrict(act, strict)
        Store.setLastRead(act, if (startNow) 0L else System.currentTimeMillis()); Store.setOnboarded(act)
        try { act.startForegroundService(Intent(act, WatchService::class.java)) } catch (e: Exception) {}
        onDone()
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val pct by animateFloatAsState(step / (ids.size - 1f), label = "p")
        LinearProgressIndicator(progress = { pct }, Modifier.fillMaxWidth().height(6.dp), color = Gold, trackColor = Ink.copy(.12f))
        AnimatedContent(step, Modifier.weight(1f), transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut()) }, label = "wiz") { s ->
            val sid = ids[s]
            if (sid == "apps") Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StepHeader(Icons.Filled.Apps, "Which apps should lock?", "Choose the apps that steal your time. Only the apps you tick here will ever be locked.")
                AppPicker(picked, { picked = it }, Modifier.weight(1f))
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when {
                    sid == "welcome" -> {
                        Spacer(Modifier.height(20.dp))
                        Image(painterResource(R.drawable.logo), "Bible Before Screen", Modifier.size(120.dp).clip(RoundedCornerShape(28.dp)))
                        Text("Bible Before Screen", fontSize = 32.sp, lineHeight = 38.sp)
                        Text("Read God's Word first. Then enjoy your phone.", fontSize = 17.sp, color = Ink.copy(.78f))
                        Panel { Text("What happens next", fontSize = 16.sp); Spacer(Modifier.height(6.dp))
                            Text("We'll ask a few short questions, then set up your locks and the permissions the app needs. It takes about 2 minutes, and you can change everything later in Settings.", fontSize = 14.sp, lineHeight = 20.sp) }
                    }
                    sid == "habit" -> {
                        StepHeader(Icons.Filled.MenuBook, "How often do you read the Bible right now?", "Be honest — there's no wrong answer. We'll use it to suggest a pace that fits you.")
                        Text("Days per week I read the Bible:", fontSize = 15.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { (0..7).forEach { d -> FilterChip(days == d, { days = d }, label = { Text("$d", fontSize = 16.sp) }) } }
                        Panel(color = Ink) { Text(if (days <= 1) "A fresh start. Small steps will build a strong habit." else if (days <= 4) "Good foundation. Let's make it every day." else "Wonderful. Let's protect that habit.", color = Gold, fontSize = 15.sp) }
                    }
                    sid == "screen" -> {
                        StepHeader(Icons.Filled.Smartphone, "How many hours a day are you on your phone?", "Not sure? Look at Settings → Digital Wellbeing. A guess is fine.")
                        Text("About ${"%.1f".format(hrs)} hours per day", fontSize = 20.sp)
                        Slider(hrs, { hrs = it }, valueRange = 1f..14f, colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Gold))
                        Panel(color = Ink) { Text("In the next 10 years, that is about ${"%.1f".format(hrs * 10f / 24f)} years of your life looking at a screen. Let's give the first part of every session to God's Word.", color = Gold, fontSize = 15.sp, lineHeight = 22.sp) }
                    }
                    sid == "gap" -> {
                        StepHeader(Icons.Filled.Timer, "How often should your apps lock?", "Your chosen apps lock again after this many hours. To open them, you read. Then they stay open until the gap runs out.")
                        Text("Lock my apps every:", fontSize = 15.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(1, 2, 3, 4, 6, 8, 12, 24).forEach { g -> FilterChip(gap == g, { gap = g }, label = { Text("$g h", fontSize = 16.sp) }) } }
                        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
                        Panel(color = Ink) { Text("Example", color = Gold, fontSize = 14.sp)
                            Text("If you read and unlock your apps at ${fmt.format(Date())}, they lock again at ${fmt.format(Date(System.currentTimeMillis() + gap * 3600000L))}. Then you read again.", color = Paper, fontSize = 15.sp, lineHeight = 22.sp) }
                    }
                    sid == "chapters" -> {
                        StepHeader(Icons.Filled.AutoStories, "How much do you read each time?", "Every time your apps lock, you read this many chapters to unlock them.")
                        Text("Chapters to read each time:", fontSize = 15.sp)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { (1..5).forEach { c -> FilterChip(chs == c, { chs = c }, label = { Text("$c", fontSize = 16.sp) }) } }
                        Text("Slowest you can finish one chapter: $secs seconds", fontSize = 15.sp)
                        Slider(secs.toFloat(), { secs = it.toInt() }, valueRange = 30f..300f, colors = SliderDefaults.colors(thumbColor = Ink, activeTrackColor = Gold))
                        Panel(color = Ink) { Text("Each chapter stays on screen for at least $secs seconds, so it can't be skipped. You can read about $chs chapter(s) in around ${chs * 4} minutes.", color = Paper, fontSize = 15.sp, lineHeight = 22.sp) }
                    }
                    sid == "times" -> {
                        StepHeader(Icons.Filled.Schedule, "Also lock at set times? (optional)", "Besides the gap, your apps can also lock at fixed times — like first thing in the morning or at night. Skip this if you only want the gap.")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Morning 6:00 AM" to 360, "Noon 12:00 PM" to 720, "Night 9:00 PM" to 1260).forEach { (n, m) -> FilterChip(m in slots, { slots = if (m in slots) slots - m else (slots + m).sorted() }, label = { Text(n) }) } }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            slots.filter { it !in listOf(360, 720, 1260) }.forEach { m -> FilterChip(true, { slots = slots - m }, label = { Text(fmtMin(m) + "  ✕") }) }
                            AssistChip({ TimePickerDialog(act, { _, h, mi -> slots = (slots + (h * 60 + mi)).distinct().sorted() }, 8, 0, false).show() }, label = { Text("Add my own time") }, leadingIcon = { Ico(Icons.Filled.Add, size = 18.dp) }) }
                    }
                    sid == "strict" -> {
                        StepHeader(Icons.Filled.Shield, "How strict should we be?", "Strict mode keeps you honest. You can change this later when you're not locked.")
                        Panel { SwitchRow("Strict mode", if (strict) "ON — recommended" else "OFF — relaxed", strict) { strict = it }
                            Spacer(Modifier.height(10.dp))
                            Text(if (strict) "• No emergency unlock\n• You must scroll to the end of every chapter\n• Phone Settings and uninstall are blocked while you're locked\n• Settings in this app are hidden while you're locked"
                                else "• One 5-minute emergency unlock a day\n• Settings stay open", fontSize = 14.sp, lineHeight = 22.sp) }
                    }
                    sid == "consent" -> {
                        StepHeader(Icons.Filled.Info, "Before we ask for permissions", "Here's exactly what this app does, in plain words.")
                        Panel { Text("To lock the apps you chose, Bible Before Screen needs to know which app is open (Usage access) and to show the reading screen on top of it (Display over other apps). It also uses notifications, your microphone only when you tap it for notes, and it keeps running in the background.\n\nEverything stays on your phone. We never read your messages, passwords or screen, and nothing is sold or shared. You can turn any permission off at any time.", fontSize = 14.sp, lineHeight = 21.sp) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(agree, { agree = it }, colors = CheckboxDefaults.colors(checkedColor = Ink, checkmarkColor = Gold)); Text("I understand and agree", fontSize = 16.sp) }
                    }
                    sid.startsWith("p:") -> PermBody(perms.first { "p:" + it.id == sid })
                    else -> { // start
                        StepHeader(Icons.Filled.CheckCircle, "You're all set", "Here's your plan.")
                        Panel { Text("Apps locked: ${picked.size}\nLock every: $gap hours\nRead to unlock: $chs chapter(s), at least $secs s each${if (slots.isNotEmpty()) "\nExtra lock times: " + slots.joinToString { fmtMin(it) } else ""}\nStrict mode: ${if (strict) "on" else "off"}", fontSize = 15.sp, lineHeight = 24.sp) }
                        if (!Perms.core(act)) Panel(color = Color(0xFFFDE7E4)) { Row(verticalAlignment = Alignment.Top) { Ico(Icons.Filled.Warning, Bad); Spacer(Modifier.width(10.dp))
                            Text("Usage access or Display over other apps is still off, so locking won't work yet. You can turn them on later in Settings → Permissions — we'll remind you until you do.", fontSize = 14.sp, lineHeight = 20.sp) } }
                        Text("When should locking begin?", fontSize = 18.sp)
                        BigButton("Start locking now", Icons.Filled.Lock) { finish(true) }
                        GhostButton("Don't start now", Icons.Filled.Schedule) { finish(false) }
                        Text("'Don't start now' waits until your first gap ends or your first set time arrives.", fontSize = 12.sp, color = Ink.copy(.7f))
                    }
                }
            }
        }
        if (id != "start" && id != "apps" || id == "apps") Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0 && id != "start") TextButton({ step-- }) { Ico(Icons.Filled.ArrowBack); Spacer(Modifier.width(4.dp)); Text("Back", color = Ink) }
            if (id != "start") {
                Spacer(Modifier.weight(1f))
                val p = if (id.startsWith("p:")) perms.first { "p:" + it.id == id } else null
                val pend = p?.granted?.invoke(act) == false
                Button({ step++ }, enabled = id != "consent" || agree, shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 26.dp, vertical = 14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (pend) Ink.copy(.12f) else Gold, contentColor = if (pend) Ink else Color.Black, disabledContainerColor = Gold.copy(.35f))) {
                    Text(if (id == "welcome") "Begin" else if (pend) "Skip for now" else "Next", fontSize = 16.sp); Spacer(Modifier.width(6.dp)); Ico(Icons.Filled.ArrowForward, if (pend) Ink else Color.Black, 20.dp) }
            }
        }
    }
}

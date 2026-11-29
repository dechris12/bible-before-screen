package com.biblebeforescreen.app
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Draft { var text by mutableStateOf(""); var title by mutableStateOf("") }
object Nav { var toNotes by mutableStateOf(false) }

@Composable fun BibleScreen(startIdx: Int, key: Int) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val t = Ticker.v
    var idx by remember(startIdx, key) { mutableIntStateOf(startIdx) }
    var tr by remember { mutableStateOf(Store.tr(ctx)) }
    var fs by remember { mutableIntStateOf(Store.font(ctx)) }
    var bookMenu by remember { mutableStateOf(false) }; var chMenu by remember { mutableStateOf(false) }; var trMenu by remember { mutableStateOf(false) }
    var chap by remember { mutableStateOf<Bible.Chap?>(null) }
    var pct by remember { mutableIntStateOf(-1) }; var reload by remember { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    LaunchedEffect(idx, tr, reload) { chap = withContext(Dispatchers.IO) { Bible.load(ctx, idx, tr) }; Store.setPos(ctx, idx); list.scrollToItem(0) }
    LaunchedEffect(AudioState.idx) { if (AudioState.active) idx = AudioState.idx }
    val b = Bible.bookOf(idx); val ch = Bible.chapterOf(idx)
    val cur = Bible.translations.first { it.id == tr }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box { OutlinedButton({ bookMenu = true }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink)) { Text(Bible.books[b].first, fontSize = 16.sp); Ico(Icons.Filled.ExpandMore) }
                DropdownMenu(bookMenu, { bookMenu = false }) { Bible.books.forEachIndexed { i, bk -> DropdownMenuItem({ Text(bk.first) }, { idx = Bible.flatIndex(i, 1); bookMenu = false }) } } }
            Spacer(Modifier.width(6.dp))
            Box { OutlinedButton({ chMenu = true }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink)) { Text("$ch", fontSize = 16.sp); Ico(Icons.Filled.ExpandMore) }
                DropdownMenu(chMenu, { chMenu = false }) { (1..Bible.books[b].second).forEach { c -> DropdownMenuItem({ Text("Chapter $c") }, { idx = Bible.flatIndex(b, c); chMenu = false }) } } }
            Spacer(Modifier.weight(1f))
            Box { TextButton({ trMenu = true }) { Text(cur.id.substringAfter('_').uppercase(), color = Ink); Ico(Icons.Filled.Language) }
                DropdownMenu(trMenu, { trMenu = false }) { Bible.translations.forEach { x -> DropdownMenuItem({ Text(x.label + if (Bible.available(ctx, x.id)) "" else "  (download)") }, { tr = x.id; Store.setTr(ctx, x.id); trMenu = false }) } } }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ idx = (idx - 1 + Bible.flat.size) % Bible.flat.size }) { Ico(Icons.Filled.SkipPrevious) }
            IconButton({ idx = (idx + 1) % Bible.flat.size }) { Ico(Icons.Filled.SkipNext) }
            IconButton({ fs = (fs - 1).coerceAtLeast(14); Store.setFont(ctx, fs) }) { Ico(Icons.Filled.TextDecrease) }
            IconButton({ fs = (fs + 1).coerceAtMost(32); Store.setFont(ctx, fs) }) { Ico(Icons.Filled.TextIncrease) }
            IconButton({ val v = chap?.verses; if (v != null) ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Bible.render(chap!!) + "\n\n— Bible Before Screen"), "Share")) }) { Ico(Icons.Filled.Share) }
            IconButton({ Draft.title = "${Bible.planRef(idx)} (${tr.substringAfter('_').uppercase()})"; Draft.text = ""; Nav.toNotes = true }) { Ico(Icons.Filled.EditNote) }
        }
        val c = chap
        if (c != null && c.verses == null) Panel { Text("Not on your phone yet", fontSize = 18.sp); Spacer(Modifier.height(4.dp))
            Text("Download ${cur.label} once (about 4–5 MB). After that it works with no internet and no data.", fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            if (pct >= 0) { LinearProgressIndicator(progress = { pct / 100f }, Modifier.fillMaxWidth(), color = Gold); Text("$pct%", fontSize = 12.sp) }
            else BigButton("Download for offline", Icons.Filled.Download) { pct = 0; scope.launch(Dispatchers.IO) { val ok = Bible.download(ctx, tr) { pct = it }
                withContext(Dispatchers.Main) { pct = -1; reload++; if (!ok) Toast.makeText(ctx, "Download failed. Check your internet.", Toast.LENGTH_LONG).show() } } } }
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            c?.verses?.let { vs -> itemsIndexed(vs) { i, v -> Text(buildAnnotatedString { withStyle(SpanStyle(color = Gold, fontWeight = FontWeight.Bold, fontSize = (fs * 0.7f).sp)) { append("${i + 1}  ") }; append(v.trim()) }, fontSize = fs.sp, lineHeight = (fs * 1.55f).sp) } }
        }
        Surface(shape = RoundedCornerShape(18.dp), color = Ink, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 10.dp)) { Text(if (AudioState.active) AudioState.title else Bible.planRef(idx), color = Paper, fontSize = 15.sp); Text("Audio Bible · plays chapter after chapter", color = Paper.copy(.7f), fontSize = 11.sp) }
                if (AudioState.active) {
                    IconButton({ AudioService.cmd(ctx, AudioService.PREV) }) { Ico(Icons.Filled.SkipPrevious, Paper) }
                    IconButton({ AudioService.cmd(ctx, AudioService.TOGGLE) }) { Ico(if (AudioState.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, Gold, 32.dp) }
                    IconButton({ AudioService.cmd(ctx, AudioService.NEXT) }) { Ico(Icons.Filled.SkipNext, Paper) }
                    IconButton({ AudioService.cmd(ctx, AudioService.STOP) }) { Ico(Icons.Filled.Stop, Paper) }
                } else IconButton({ AudioService.start(ctx, idx, tr) }) { Ico(Icons.Filled.PlayArrow, Gold, 34.dp) }
            }
        }
    }
}

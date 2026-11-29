package com.biblebeforescreen.app
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object NotePlayer {
    private var mp: MediaPlayer? = null
    var current by mutableStateOf<String?>(null)
    fun toggle(path: String) {
        if (current == path) { stop(); return }
        stop()
        try { mp = MediaPlayer().apply { setDataSource(path); prepare(); setOnCompletionListener { current = null }; start() }; current = path } catch (e: Exception) { current = null }
    }
    fun stop() { try { mp?.release() } catch (e: Exception) {}; mp = null; current = null }
}

private fun fmtDate(ms: Long) = SimpleDateFormat("d MMM yyyy · h:mm a", Locale.getDefault()).format(Date(ms))
private fun fmtSecs(s: Int) = "%d:%02d".format(s / 60, s % 60)

@Composable fun NotesScreen() {
    val act = LocalContext.current as ComponentActivity
    var view by remember { mutableIntStateOf(if (Draft.title.isNotBlank() || Draft.text.isNotBlank()) 1 else 0) }
    var list by remember { mutableStateOf(Store.notes(act)) }
    Column(Modifier.fillMaxSize()) {
        Text("Notes", fontSize = 28.sp, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
        TabRow(selectedTabIndex = view, containerColor = Paper, contentColor = Ink) {
            Tab(view == 0, { NotePlayer.stop(); view = 0 }, text = { Text("Saved notes (${list.size})") }, icon = { Ico(Icons.Filled.Bookmarks) })
            Tab(view == 1, { view = 1 }, text = { Text("New note") }, icon = { Ico(Icons.Filled.Add) })
        }
        AnimatedContent(view, Modifier.weight(1f), label = "notes") { v ->
            if (v == 0) SavedNotes(list, { list = it; Store.saveNotes(act, it) }) { view = 1 }
            else NewNote { list = Store.notes(act); view = 0 }
        }
    }
}

@Composable fun SavedNotes(list: List<Note>, onChange: (List<Note>) -> Unit, onNew: () -> Unit) {
    var filter by remember { mutableStateOf("All") }; var q by remember { mutableStateOf("") }
    var del by remember { mutableStateOf<Note?>(null) }; var edit by remember { mutableStateOf<Note?>(null) }
    val shown = list.filter { n -> (filter == "All" || (filter == "Audio" && n.audio != null) || (filter == "Text" && n.text.isNotBlank())) &&
        (q.isBlank() || n.title.contains(q, true) || n.text.contains(q, true)) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (list.isEmpty()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Ico(Icons.Filled.EditNote, Gold, 64.dp); Spacer(Modifier.height(8.dp))
                Text("No notes yet", fontSize = 22.sp); Text("Write down what God shows you, or record your voice.", color = Ink.copy(.7f), fontSize = 14.sp)
                Spacer(Modifier.height(16.dp)); BigButton("Create your first note", Icons.Filled.Add) { onNew() }
            }
        } else {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true, placeholder = { Text("Search notes") }, leadingIcon = { Ico(Icons.Filled.Search) }, shape = RoundedCornerShape(14.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Text", "Audio").forEach { f -> FilterChip(filter == f, { filter = f }, label = { Text(f) }) } }
            if (shown.isEmpty()) Text("No notes match.", color = Ink.copy(.7f), modifier = Modifier.padding(top = 20.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(shown, key = { it.id }) { n ->
                    val isAudio = n.audio != null; val exists = n.audio?.let { File(it).exists() } == true
                    Panel { Row(verticalAlignment = Alignment.Top) {
                        Surface(shape = CircleShape, color = Ink) { Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { Ico(if (isAudio) Icons.Filled.Mic else Icons.Filled.EditNote, Gold, 22.dp) } }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.title, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text((if (isAudio) "Audio note · " else "Text note · ") + fmtDate(n.id), fontSize = 12.sp, color = Ink.copy(.65f))
                            if (n.text.isNotBlank()) Text(n.text, fontSize = 14.sp, color = Ink.copy(.85f), maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            if (isAudio && !exists) Text("Audio file is missing", fontSize = 12.sp, color = Bad)
                        } }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            if (isAudio && exists) { val playing = NotePlayer.current == n.audio
                                FilledTonalButton({ NotePlayer.toggle(n.audio!!) }, colors = ButtonDefaults.filledTonalButtonColors(containerColor = Gold, contentColor = Color.Black)) {
                                    Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text(if (playing) "Stop" else "Play") }
                                Spacer(Modifier.weight(1f)) } else Spacer(Modifier.weight(1f))
                            IconButton({ edit = n }) { Ico(Icons.Filled.Edit) }
                            IconButton({ del = n }) { Ico(Icons.Filled.Delete, Bad) }
                        } }
                }
            }
        }
    }
    del?.let { n -> AlertDialog(onDismissRequest = { del = null }, title = { Text("Delete this note?") }, text = { Text("\"${n.title}\" will be removed for good.") },
        confirmButton = { TextButton({ if (NotePlayer.current == n.audio) NotePlayer.stop(); n.audio?.let { File(it).delete() }; onChange(list.filter { it.id != n.id }); del = null }) { Text("Delete", color = Bad) } },
        dismissButton = { TextButton({ del = null }) { Text("Cancel", color = Ink) } }) }
    edit?.let { n -> var t by remember(n.id) { mutableStateOf(n.title) }; var x by remember(n.id) { mutableStateOf(n.text) }
        AlertDialog(onDismissRequest = { edit = null }, title = { Text("Edit note") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(t, { t = it }, Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true, isError = t.isBlank())
            if (n.audio == null) OutlinedTextField(x, { x = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp), label = { Text("Note") }) } },
            confirmButton = { TextButton({ if (t.isNotBlank()) { onChange(list.map { if (it.id == n.id) it.copy(title = t.trim(), text = x) else it }); edit = null } }) { Text("Save", color = Ink) } },
            dismissButton = { TextButton({ edit = null }) { Text("Cancel", color = Ink) } }) }
}

@Composable fun NewNote(onSaved: () -> Unit) {
    val act = LocalContext.current as ComponentActivity
    var mode by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf(Draft.title) }
    var titleErr by remember { mutableStateOf(false) }; var bodyErr by remember { mutableStateOf("") }
    val recState = remember { mutableStateOf<MediaRecorder?>(null) }; val pathState = remember { mutableStateOf<String?>(null) }
    val saved = remember { mutableStateOf(false) }
    val rec = recState.value; val path = pathState.value
    var secs by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { try { recState.value?.stop() } catch (e: Exception) {}; recState.value?.release(); NotePlayer.stop(); if (!saved.value) pathState.value?.let { File(it).delete() } } }
    LaunchedEffect(rec != null) { if (rec != null) { secs = 0; while (true) { delay(1000); secs++ } } }
    val dictate = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val s = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull(); if (s != null) { Draft.text = (Draft.text + " " + s).trim(); bodyErr = "" } }
    fun needMic(): Boolean { if (Perms.mic(act)) return false; act.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 2); Toast.makeText(act, "Allow the microphone, then tap again.", Toast.LENGTH_LONG).show(); return true }
    fun startRec() { if (needMic()) return
        try { path?.let { File(it).delete() }; val f = File(act.filesDir, "note_${System.currentTimeMillis()}.m4a")
            val m = MediaRecorder(); m.setAudioSource(MediaRecorder.AudioSource.MIC); m.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); m.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            m.setOutputFile(f.path); m.prepare(); m.start(); recState.value = m; pathState.value = f.path; bodyErr = "" } catch (e: Exception) { recState.value = null; Toast.makeText(act, "Couldn't start recording.", Toast.LENGTH_LONG).show() } }
    fun stopRec() { try { recState.value?.stop() } catch (e: Exception) {}; recState.value?.release(); recState.value = null }
    fun save() {
        if (title.isBlank()) { titleErr = true; return }
        if (mode == 0) { if (Draft.text.isBlank()) { bodyErr = "Write something first."; return } }
        else { if (rec != null) { bodyErr = "Stop the recording first."; return }; if (path == null) { bodyErr = "Record something first."; return } }
        val n = Note(System.currentTimeMillis(), title.trim(), if (mode == 0) Draft.text else "", if (mode == 1) path else null)
        Store.saveNotes(act, listOf(n) + Store.notes(act)); saved.value = true
        Draft.text = ""; Draft.title = ""; Toast.makeText(act, "Note saved", Toast.LENGTH_SHORT).show(); onSaved()
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(mode == 0, { if (rec == null) { mode = 0; bodyErr = "" } }, label = { Text("Write") }, leadingIcon = { Ico(Icons.Filled.EditNote, size = 18.dp) })
            FilterChip(mode == 1, { mode = 1; bodyErr = "" }, label = { Text("Record audio") }, leadingIcon = { Ico(Icons.Filled.Mic, size = 18.dp) }) }
        OutlinedTextField(title, { title = it; titleErr = false }, Modifier.fillMaxWidth(), label = { Text("Title (required)") }, singleLine = true, isError = titleErr,
            supportingText = { if (titleErr) Text("Please give your note a title.", color = Bad) }, shape = RoundedCornerShape(14.dp))
        if (mode == 0) {
            OutlinedTextField(Draft.text, { Draft.text = it; bodyErr = "" }, Modifier.fillMaxWidth().heightIn(min = 180.dp), label = { Text("What is God saying to you?") }, isError = bodyErr.isNotBlank(), shape = RoundedCornerShape(14.dp))
            GhostButton("Speak to text", Icons.Filled.Mic) { if (!needMic()) try { dictate.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)) } catch (e: Exception) { Toast.makeText(act, "Voice typing isn't available on this phone.", Toast.LENGTH_LONG).show() } }
        } else {
            Panel { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (rec != null) "Recording…" else if (path != null) "Recording ready" else "Tap the button to start", fontSize = 16.sp, color = if (rec != null) Bad else Ink)
                Text(fmtSecs(secs), fontSize = 38.sp); Spacer(Modifier.height(8.dp))
                Surface(shape = CircleShape, color = if (rec != null) Bad else Ink, modifier = Modifier.size(84.dp).clickable { if (rec == null) startRec() else stopRec() }) {
                    Box(contentAlignment = Alignment.Center) { Ico(if (rec != null) Icons.Filled.Stop else Icons.Filled.Mic, if (rec != null) Color.White else Gold, 38.dp) } }
                if (path != null && rec == null) { Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val playing = NotePlayer.current == path
                    OutlinedButton({ NotePlayer.toggle(path) }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink)) { Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Text(if (playing) "Stop" else "Listen") }
                    OutlinedButton({ NotePlayer.stop(); File(path).delete(); pathState.value = null; secs = 0 }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Bad)) { Icon(Icons.Filled.Delete, null); Text("Discard") } } }
            } }
        }
        if (bodyErr.isNotBlank()) Text(bodyErr, color = Bad, fontSize = 14.sp)
        BigButton(if (mode == 0) "Save text note" else "Save audio note", Icons.Filled.Check) { save() }
    }
}

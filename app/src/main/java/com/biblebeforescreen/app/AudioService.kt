package com.biblebeforescreen.app
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.*
import java.util.Locale

object AudioState {
    var playing by mutableStateOf(false); var active by mutableStateOf(false)
    var idx by mutableIntStateOf(0); var title by mutableStateOf("")
}

/** Audio Bible: reads chapter after chapter, with notification controls (previous, pause/play, next, stop). */
class AudioService : Service() {
    companion object {
        const val PLAY = "bbs.play"; const val TOGGLE = "bbs.toggle"; const val NEXT = "bbs.next"; const val PREV = "bbs.prev"; const val STOP = "bbs.stop"
        fun start(c: Context, idx: Int, tr: String) { c.startForegroundService(Intent(c, AudioService::class.java).setAction(PLAY).putExtra("i", idx).putExtra("tr", tr)) }
        fun cmd(c: Context, a: String) { try { c.startService(Intent(c, AudioService::class.java).setAction(a)) } catch (e: Exception) {} }
    }
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: (() -> Unit)? = null
    private lateinit var session: MediaSession
    private val h = Handler(Looper.getMainLooper())
    private var idx = 0; private var tr = "en_kjv"; private var chunks: List<String> = emptyList()
    private var pos = 0; private var gen = 0; private var playing = false; private var title = ""

    private fun parse(id: String?): Pair<Int, Int>? = id?.split(":")?.let { if (it.size == 2) (it[0].toIntOrNull() ?: -1) to (it[1].toIntOrNull() ?: -1) else null }
    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) { parse(utteranceId)?.let { (g, i) -> h.post { if (g == gen) pos = i } } }
        override fun onDone(utteranceId: String?) { parse(utteranceId)?.let { (g, i) -> h.post { if (g == gen) { pos = i + 1; if (i >= chunks.lastIndex) move(1) } } } }
        @Deprecated("Deprecated in Java") override fun onError(utteranceId: String?) {}
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("audio", "Audio Bible", NotificationManager.IMPORTANCE_LOW))
        session = MediaSession(this, "BBS"); session.isActive = true
        session.setCallback(object : MediaSession.Callback() {
            override fun onPlay() { setPlaying(true) }
            override fun onPause() { setPlaying(false) }
            override fun onSkipToNext() { move(1) }
            override fun onSkipToPrevious() { move(-1) }
            override fun onStop() { quit() }
        })
        tts = TextToSpeech(this) { st ->
            ready = st == TextToSpeech.SUCCESS
            if (ready) { tts?.setOnUtteranceProgressListener(listener); applyVoice() }
            pending?.invoke(); pending = null
        }
    }

    private fun applyVoice() {
        val t = tts ?: return
        t.setSpeechRate(Store.rate(this))
        val lang = tr.substringBefore('_')
        val v = Store.voice(this)?.let { n -> t.voices?.firstOrNull { it.name == n && it.locale.language == lang } }
        if (v != null) t.setVoice(v) else t.setLanguage(Locale(lang))
    }
    private fun loadChapter() {
        val c = Bible.load(this, idx, tr); title = c.ref
        chunks = listOf("${c.ref}.") + (c.verses?.map { it.trim() } ?: listOf("This Bible is not downloaded on your phone yet."))
        pos = 0; AudioState.idx = idx; AudioState.title = title; Store.setPos(this, idx)
    }
    private fun speakFrom(p: Int) {
        val t = tts ?: return
        gen++; val g = gen; t.stop()
        chunks.drop(p).forEachIndexed { k, s -> t.speak(s, if (k == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$g:${p + k}") }
    }
    private fun setPlaying(b: Boolean) {
        playing = b
        if (b) { if (ready) speakFrom(pos) else pending = { speakFrom(pos) } } else { gen++; tts?.stop() }
        refresh()
    }
    private fun move(d: Int) {
        idx = (idx + d + Bible.flat.size) % Bible.flat.size; loadChapter()
        if (playing) { if (ready) speakFrom(0) else pending = { speakFrom(0) } }
        refresh()
    }
    private fun quit() {
        playing = false; gen++; tts?.stop(); AudioState.active = false; AudioState.playing = false
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }

    private fun pi(a: String, code: Int) = PendingIntent.getService(this, code, Intent(this, AudioService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun build(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "audio").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title.ifBlank { "Audio Bible" })
            .setContentText("Bible Before Screen · Audio Bible").setContentIntent(open).setOnlyAlertOnce(true).setColor(0xFFC9973B.toInt()).setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Previous", pi(PREV, 1)).build())
            .addAction(Notification.Action.Builder(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (playing) "Pause" else "Play", pi(TOGGLE, 2)).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Next", pi(NEXT, 3)).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", pi(STOP, 4)).build())
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2)).build()
    }
    private fun refresh() {
        AudioState.playing = playing
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title).putString(MediaMetadata.METADATA_KEY_ARTIST, "Bible Before Screen").build())
        session.setPlaybackState(PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP)
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, 0, 1f).build())
        getSystemService(NotificationManager::class.java).notify(3, build())
    }
    private fun fg() { val n = build(); if (Build.VERSION.SDK_INT >= 34) startForeground(3, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(3, n) }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (i == null) return START_NOT_STICKY
        when (i.action) {
            PLAY -> {
                idx = i.getIntExtra("i", 0); tr = i.getStringExtra("tr") ?: "en_kjv"
                AudioState.active = true; playing = true; loadChapter(); fg(); applyVoice()
                if (ready) speakFrom(0) else pending = { applyVoice(); speakFrom(0) }
                refresh()
            }
            TOGGLE -> setPlaying(!playing)
            NEXT -> move(1)
            PREV -> move(-1)
            STOP -> quit()
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() { tts?.shutdown(); session.release(); AudioState.playing = false; AudioState.active = false; super.onDestroy() }
    override fun onBind(i: Intent?): IBinder? = null
}

package com.biblebeforescreen.app
import android.content.Context
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Bible {
    val books: List<Pair<String, Int>> = ("Genesis:50,Exodus:40,Leviticus:27,Numbers:36,Deuteronomy:34,Joshua:24,Judges:21,Ruth:4,1 Samuel:31,2 Samuel:24,1 Kings:22,2 Kings:25,1 Chronicles:29,2 Chronicles:36,Ezra:10,Nehemiah:13,Esther:10,Job:42,Psalms:150,Proverbs:31,Ecclesiastes:12,Song of Solomon:8,Isaiah:66,Jeremiah:52,Lamentations:5,Ezekiel:48,Daniel:12,Hosea:14,Joel:3,Amos:9,Obadiah:1,Jonah:4,Micah:7,Nahum:3,Habakkuk:3,Zephaniah:3,Haggai:2,Zechariah:14,Malachi:4,Matthew:28,Mark:16,Luke:24,John:21,Acts:28,Romans:16,1 Corinthians:16,2 Corinthians:13,Galatians:6,Ephesians:6,Philippians:4,Colossians:4,1 Thessalonians:5,2 Thessalonians:3,1 Timothy:6,2 Timothy:4,Titus:3,Philemon:1,Hebrews:13,James:5,1 Peter:5,2 Peter:3,1 John:5,2 John:1,3 John:1,Jude:1,Revelation:22")
        .split(",").map { val s = it.split(":"); s[0] to s[1].toInt() }
    val flat: List<Pair<String, Int>> = books.flatMap { b -> (1..b.second).map { b.first to it } }
    private val startOf: IntArray = IntArray(books.size).also { var s = 0; books.forEachIndexed { i, b -> it[i] = s; s += b.second } }
    fun flatIndex(book: Int, ch: Int) = startOf[book] + ch - 1
    fun bookOf(i: Int): Int { val x = i % flat.size; var b = books.size - 1; while (startOf[b] > x) b--; return b }
    fun chapterOf(i: Int) = i % flat.size - startOf[bookOf(i)] + 1
    fun startIndex() = flatIndex(books.indexOfFirst { it.first == "John" }, 1)
    fun planRef(i: Int) = "${books[bookOf(i)].first} ${chapterOf(i)}"

    data class Tr(val id: String, val label: String, val lang: String, val bundled: Boolean = false)
    val translations = listOf(
        Tr("en_kjv", "King James Version (KJV)", "English", true), Tr("en_bbe", "Bible in Basic English (BBE)", "English", true),
        Tr("es_rvr", "Reina Valera", "Español"), Tr("pt_nvi", "Nova Versão Internacional", "Português"), Tr("pt_acf", "Almeida Corrigida Fiel", "Português"),
        Tr("fr_apee", "La Bible de l'Épée", "Français"), Tr("de_schlachter", "Schlachter", "Deutsch"), Tr("zh_cuv", "Chinese Union Version", "中文"),
        Tr("ko_ko", "Korean Version", "한국어"), Tr("ar_svd", "Arabic Van Dyck", "العربية"))

    class Chap(val ref: String, val verses: List<String>?)
    private val cache = HashMap<String, JSONArray>()
    private fun file(c: Context, id: String) = File(File(c.filesDir, "bibles").apply { mkdirs() }, "$id.json")
    private fun hasAsset(c: Context, id: String) = try { c.assets.open("bibles/$id.json").close(); true } catch (e: Exception) { false }
    fun available(c: Context, id: String) = file(c, id).exists() || hasAsset(c, id)
    fun delete(c: Context, id: String) { file(c, id).delete(); synchronized(cache) { cache.remove(id) } }

    private fun root(c: Context, id: String): JSONArray? {
        synchronized(cache) { cache[id]?.let { return it } }
        return try {
            val f = file(c, id)
            val txt = if (f.exists()) f.readText() else c.assets.open("bibles/$id.json").bufferedReader().readText()
            val j = JSONArray(txt.trimStart('\uFEFF')); synchronized(cache) { cache[id] = j }; j
        } catch (e: Exception) { null }
    }
    private fun verses(c: Context, b: Int, ch: Int, tr: String): List<String>? {
        val r = root(c, tr) ?: return null
        return try { val a = r.getJSONObject(b).getJSONArray("chapters").getJSONArray(ch - 1); (0 until a.length()).map { a.getString(it) } } catch (e: Exception) { null }
    }
    fun load(c: Context, i: Int, tr: String): Chap { val b = bookOf(i); val ch = chapterOf(i); return Chap("${books[b].first} $ch", verses(c, b, ch, tr)) }
    fun render(ch: Chap) = if (ch.verses == null) "This Bible is not on your phone yet.\n\nOpen Settings → Bible & offline and download it once. After that it works with no internet."
        else ch.ref + "\n\n" + ch.verses.mapIndexed { i, v -> "${i + 1}  ${v.trim()}" }.joinToString("\n\n")

    /** Blocking. Downloads one translation (about 4–5 MB) so it works offline forever. */
    fun download(c: Context, id: String, onPct: (Int) -> Unit): Boolean = try {
        val k = URL("https://raw.githubusercontent.com/thiagobodruk/bible/master/json/$id.json").openConnection() as HttpURLConnection
        k.connectTimeout = 20000; k.readTimeout = 60000
        val total = k.contentLength; val tmp = File(file(c, id).path + ".tmp")
        k.inputStream.use { i -> tmp.outputStream().use { o -> val buf = ByteArray(16384); var n = 0; var sum = 0L
            while (i.read(buf).also { n = it } > 0) { o.write(buf, 0, n); sum += n; if (total > 0) onPct((sum * 100 / total).toInt()) } } }
        JSONArray(tmp.readText().trimStart('\uFEFF'))
        val ok = tmp.renameTo(file(c, id)); synchronized(cache) { cache.remove(id) }; ok
    } catch (e: Exception) { false }
}

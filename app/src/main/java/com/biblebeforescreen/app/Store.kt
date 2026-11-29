package com.biblebeforescreen.app
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class Note(val id: Long, val title: String, val text: String, val audio: String?)

object Store {
    private fun p(c: Context) = c.getSharedPreferences("sk", 0)
    fun blocked(c: Context): Set<String> = p(c).getStringSet("blocked", emptySet()) ?: emptySet()
    fun setBlocked(c: Context, s: Set<String>) = p(c).edit().putStringSet("blocked", s.toSet()).apply()
    fun slots(c: Context): List<Int> = (p(c).getString("slots", "480,1260") ?: "").split(",").mapNotNull { it.toIntOrNull() }.sorted()
    fun setSlots(c: Context, s: List<Int>) = p(c).edit().putString("slots", s.sorted().joinToString(",")).apply()
    fun lastRead(c: Context) = p(c).getLong("last", 0L)
    fun readSeconds(c: Context) = p(c).getInt("secs", 60)
    fun setReadSeconds(c: Context, v: Int) = p(c).edit().putInt("secs", v).apply()
    fun tr(c: Context) = p(c).getString("tr", "kjv") ?: "kjv"
    fun setTr(c: Context, v: String) = p(c).edit().putString("tr", v).apply()
    private fun today() = System.currentTimeMillis() / 86400000L
    fun markRead(c: Context) {
        val d = (p(c).getString("days", "") ?: "").split(",").filter { it.isNotBlank() }.toMutableSet(); d.add(today().toString())
        p(c).edit().putLong("last", System.currentTimeMillis()).putString("days", d.joinToString(",")).apply()
    }
    fun streak(c: Context): Int {
        val d = (p(c).getString("days", "") ?: "").split(",").mapNotNull { it.toLongOrNull() }.toSet()
        var x = if (today() in d) today() else today() - 1; var n = 0
        while (x in d) { n++; x-- }; return n
    }
    fun onboarded(c: Context) = p(c).getBoolean("ob", false)
    fun setOnboarded(c: Context) = p(c).edit().putBoolean("ob", true).apply()
    fun plan(c: Context) = p(c).getInt("plan", Bible.startIndex())
    fun advance(c: Context) = p(c).edit().putInt("plan", (plan(c) + 1) % Bible.flat.size).apply()
    fun font(c: Context) = p(c).getInt("font", 19)
    fun setFont(c: Context, v: Int) = p(c).edit().putInt("font", v).apply()
    fun strict(c: Context) = p(c).getBoolean("strict", true)
    fun setStrict(c: Context, v: Boolean) = p(c).edit().putBoolean("strict", v).apply()
    fun emergencyAvailable(c: Context) = !strict(c) && p(c).getLong("emgDay", -1L) != today()
    fun useEmergency(c: Context) = p(c).edit().putLong("emg", System.currentTimeMillis() + 300000L).putLong("emgDay", today()).apply()
    fun isDue(c: Context): Boolean {
        if (System.currentTimeMillis() < p(c).getLong("emg", 0L)) return false
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val past = slots(c).filter { it <= nowMin }.maxOrNull() ?: return false
        val t = (now.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, past / 60); set(Calendar.MINUTE, past % 60); set(Calendar.SECOND, 0) }.timeInMillis
        return lastRead(c) < t
    }
    fun notes(c: Context): List<Note> = try {
        val a = JSONArray(p(c).getString("notes", "[]")); (0 until a.length()).map { val o = a.getJSONObject(it)
            Note(o.getLong("id"), o.getString("t"), o.getString("x"), if (o.has("a")) o.getString("a") else null) }
    } catch (e: Exception) { emptyList() }
    fun saveNotes(c: Context, l: List<Note>) {
        val a = JSONArray(); l.forEach { a.put(JSONObject().put("id", it.id).put("t", it.title).put("x", it.text).apply { if (it.audio != null) put("a", it.audio) }) }
        p(c).edit().putString("notes", a.toString()).apply()
    }
}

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
    /** extra fixed lock times, minutes from midnight (may be empty) */
    fun slots(c: Context): List<Int> = (p(c).getString("slots2", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.sorted()
    fun setSlots(c: Context, s: List<Int>) = p(c).edit().putString("slots2", s.distinct().sorted().joinToString(",")).apply()
    /** hours between locks; 0 = off */
    fun gap(c: Context) = p(c).getInt("gap", 3)
    fun setGap(c: Context, v: Int) = p(c).edit().putInt("gap", v).apply()
    fun chapters(c: Context) = p(c).getInt("chs", 1)
    fun setChapters(c: Context, v: Int) = p(c).edit().putInt("chs", v).apply()
    fun readSeconds(c: Context) = p(c).getInt("secs", 60)
    fun setReadSeconds(c: Context, v: Int) = p(c).edit().putInt("secs", v).apply()
    fun lastRead(c: Context) = p(c).getLong("last", 0L)
    fun setLastRead(c: Context, v: Long) = p(c).edit().putLong("last", v).apply()
    fun tr(c: Context) = p(c).getString("tr2", "en_kjv") ?: "en_kjv"
    fun setTr(c: Context, v: String) = p(c).edit().putString("tr2", v).apply()
    fun font(c: Context) = p(c).getInt("font", 19)
    fun setFont(c: Context, v: Int) = p(c).edit().putInt("font", v).apply()
    fun voice(c: Context): String? = p(c).getString("voice", null)
    fun setVoice(c: Context, v: String?) = p(c).edit().putString("voice", v).apply()
    fun rate(c: Context) = p(c).getFloat("rate", 0.95f)
    fun setRate(c: Context, v: Float) = p(c).edit().putFloat("rate", v).apply()
    fun strict(c: Context) = p(c).getBoolean("strict", true)
    fun setStrict(c: Context, v: Boolean) = p(c).edit().putBoolean("strict", v).apply()
    fun onboarded(c: Context) = p(c).getBoolean("ob", false)
    fun setOnboarded(c: Context) = p(c).edit().putBoolean("ob", true).apply()
    fun noRemind(c: Context) = p(c).getBoolean("norem", false)
    fun setNoRemind(c: Context, v: Boolean) = p(c).edit().putBoolean("norem", v).apply()
    fun remind(c: Context) = p(c).getBoolean("remind", true)
    fun setRemind(c: Context, v: Boolean) = p(c).edit().putBoolean("remind", v).apply()
    fun plan(c: Context) = p(c).getInt("plan", Bible.startIndex())
    fun advance(c: Context, n: Int) = p(c).edit().putInt("plan", (plan(c) + n) % Bible.flat.size).apply()
    fun pos(c: Context) = p(c).getInt("pos", plan(c))
    fun setPos(c: Context, v: Int) = p(c).edit().putInt("pos", v).apply()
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
    fun emergencyAvailable(c: Context) = !strict(c) && p(c).getLong("emgDay", -1L) != today()
    fun useEmergency(c: Context) = p(c).edit().putLong("emg", System.currentTimeMillis() + 300000L).putLong("emgDay", today()).apply()

    /** Locked when the gap since your last reading has passed, or a fixed time has passed since your last reading. */
    fun isDue(c: Context): Boolean {
        val now = System.currentTimeMillis()
        if (now < p(c).getLong("emg", 0L)) return false
        val g = gap(c)
        if (g > 0 && now - lastRead(c) >= g * 3600000L) return true
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val past = slots(c).filter { it <= nowMin }.maxOrNull() ?: return false
        val t = (cal.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, past / 60); set(Calendar.MINUTE, past % 60); set(Calendar.SECOND, 0) }.timeInMillis
        return lastRead(c) < t
    }
    /** 0 = locked now, -1 = nothing scheduled, else epoch millis of next lock */
    fun nextLock(c: Context): Long {
        if (isDue(c)) return 0L
        val now = System.currentTimeMillis(); val cands = mutableListOf<Long>()
        val g = gap(c); if (g > 0) cands += lastRead(c) + g * 3600000L
        val cal = Calendar.getInstance()
        for (s in slots(c)) for (d in 0..1) {
            val t = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, d); set(Calendar.HOUR_OF_DAY, s / 60); set(Calendar.MINUTE, s % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
            if (t > now) { cands += t; break }
        }
        return cands.minOrNull() ?: -1L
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

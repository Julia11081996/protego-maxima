package com.protegimaxma.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class Task(
    val id: Long,
    val text: String,
    val date: String,
    val time: String,
    val done: Boolean,
    val important: Boolean,
    val repeat: String
)

object Store {
    private const val PREFS = "pm_store"

    private fun p(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    fun addDays(base: String, days: Int): String {
        return try {
            val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            cal.time = f.parse(base) ?: return base
            cal.add(Calendar.DAY_OF_YEAR, days)
            f.format(cal.time)
        } catch (e: Exception) { base }
    }

    fun weekday(base: String): Int {
        return try {
            val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            cal.time = f.parse(base) ?: return 1
            val d = cal.get(Calendar.DAY_OF_WEEK)
            if (d == Calendar.SUNDAY) 7 else d - 1
        } catch (e: Exception) { 1 }
    }

    fun nextId(): Long = System.currentTimeMillis() + (0..999).random()

    // ---------- TASKS ----------
    fun tasks(c: Context): MutableList<Task> {
        val out = mutableListOf<Task>()
        try {
            val arr = JSONArray(p(c).getString("tasks", "[]")!!)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Task(
                        o.optLong("id"), o.optString("text"), o.optString("date", today()),
                        o.optString("time", ""), o.optBoolean("done", false),
                        o.optBoolean("important", false), o.optString("repeat", "")
                    )
                )
            }
        } catch (e: Exception) {}
        return out
    }

    fun saveTasks(c: Context, list: List<Task>) {
        val arr = JSONArray()
        for (t in list) {
            arr.put(
                JSONObject()
                    .put("id", t.id).put("text", t.text).put("date", t.date)
                    .put("time", t.time).put("done", t.done)
                    .put("important", t.important).put("repeat", t.repeat)
            )
        }
        p(c).edit().putString("tasks", arr.toString()).apply()
    }

    fun carryOver(c: Context) {
        val list = tasks(c)
        val t0 = today()
        var changed = false
        for (t in list.toList()) {
            if (t.repeat.isNotEmpty() && !t.done && t.date < t0) {
                var d = addDays(t.date, 1)
                if (t.repeat.startsWith("week:")) {
                    val days = t.repeat.substring(5).split(",").mapNotNull { it.trim().toIntOrNull() }
                    if (days.isNotEmpty()) {
                        var guard = 0
                        while (weekday(d) !in days && guard < 15) { d = addDays(d, 1); guard++ }
                    }
                }
                val i = list.indexOf(t)
                if (i >= 0) { list[i] = t.copy(date = d); changed = true }
            }
        }
        if (changed) saveTasks(c, list)
    }

    // ---------- PURCHASES ----------
    fun purchases(c: Context): MutableList<Pair<Long, Pair<String, Boolean>>> {
        val out = mutableListOf<Pair<Long, Pair<String, Boolean>>>()
        try {
            val arr = JSONArray(p(c).getString("purchases", "[]")!!)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(o.optLong("id") to (o.optString("text") to o.optBoolean("done", false)))
            }
        } catch (e: Exception) {}
        return out
    }

    fun savePurchases(c: Context, list: List<Pair<Long, Pair<String, Boolean>>>) {
        val arr = JSONArray()
        for ((id, t) in list) arr.put(JSONObject().put("id", id).put("text", t.first).put("done", t.second))
        p(c).edit().putString("purchases", arr.toString()).apply()
    }

    // ---------- NOTES ----------
    fun notes(c: Context): MutableList<String> {
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(p(c).getString("notes", "[]")!!)
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        } catch (e: Exception) {}
        return out
    }

    fun saveNotes(c: Context, list: List<String>) {
        val arr = JSONArray()
        for (n in list) arr.put(n)
        p(c).edit().putString("notes", arr.toString()).apply()
    }

    // ---------- MEMORIES ----------
    fun memories(c: Context): MutableList<String> {
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(p(c).getString("memories", "[]")!!)
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        } catch (e: Exception) {}
        return out
    }

    fun saveMemories(c: Context, list: List<String>) {
        val arr = JSONArray()
        for (n in list) arr.put(n)
        p(c).edit().putString("memories", arr.toString()).apply()
    }

    // ---------- ENERGY ----------
    fun energy(c: Context): Int = p(c).getInt("energy", 0)
    fun setEnergy(c: Context, v: Int) { p(c).edit().putInt("energy", v).apply() }

    // ---------- WALLPAPER ----------
    fun bgOverride(c: Context): Int = p(c).getInt("bg", 0) // 0 auto, 1..4 season
    fun setBgOverride(c: Context, v: Int) { p(c).edit().putInt("bg", v).apply() }

    // ---------- AI ----------
    fun yandexKey(c: Context): String = p(c).getString("yandex", "") ?: ""
    fun setYandexKey(c: Context, v: String) { p(c).edit().putString("yandex", v).apply() }

    // ---------- RITUALS ----------
    fun rituals(c: Context): MutableList<String> {
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(p(c).getString("rituals", "[]")!!)
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        } catch (e: Exception) {}
        return out
    }

    fun saveRituals(c: Context, list: List<String>) {
        val arr = JSONArray()
        for (r in list) arr.put(r)
        p(c).edit().putString("rituals", arr.toString()).apply()
    }

    fun ritualEnabled(c: Context): Boolean = p(c).getBoolean("ritual_on", false)
    fun setRitualEnabled(c: Context, v: Boolean) {
        p(c).edit().putBoolean("ritual_on", v).apply()
    }

    // ---------- COUNTERS / STREAK ----------
    fun bumpCounter(c: Context, key: String, by: Int = 1) {
        p(c).edit().putInt("cnt_$key", p(c).getInt("cnt_$key", 0) + by).apply()
    }
    fun counter(c: Context, key: String): Int = p(c).getInt("cnt_$key", 0)

    fun streak(c: Context): Int {
        val s = p(c).getStringSet("streak", emptySet()) ?: emptySet()
        val t0 = today()
        var d = t0
        var n = 0
        while (s.contains(d)) {
            n++
            d = addDays(d, -1)
            if (n > 400) break
        }
        return n
    }

    fun markDoneDay(c: Context) {
        val s = (p(c).getStringSet("streak", emptySet()) ?: emptySet()).toMutableSet()
        s.add(today())
        p(c).edit().putStringSet("streak", s).apply()
    }
}

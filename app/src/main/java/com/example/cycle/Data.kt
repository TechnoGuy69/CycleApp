package com.example.cycle

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** flow: 0 none, 1 light, 2 medium, 3 heavy. A day with flow > 0 is a period day. */
data class Day(val flow: Int = 0, val symptoms: Set<String> = emptySet(), val note: String = "")

val FLOW_NAMES = listOf("None", "Light", "Medium", "Heavy")
val SYMPTOMS = listOf("Cramps", "Headache", "Bloating", "Mood swings", "Fatigue", "Acne", "Spotting", "Cravings")

class Store(ctx: Context) {
    private val app = ctx.applicationContext
    private val p = app.getSharedPreferences("cycle", Context.MODE_PRIVATE)

    fun load(): Map<LocalDate, Day> {
        val o = JSONObject(p.getString("days", "{}")!!)
        return o.keys().asSequence().associate { k ->
            val d = o.getJSONObject(k)
            val s = d.getJSONArray("s")
            LocalDate.parse(k) to Day(d.getInt("f"), (0 until s.length()).map { s.getString(it) }.toSet(), d.optString("n"))
        }
    }

    fun save(m: Map<LocalDate, Day>) {
        val o = JSONObject()
        m.forEach { (k, v) ->
            o.put(k.toString(), JSONObject().put("f", v.flow).put("s", JSONArray(v.symptoms.toList())).put("n", v.note))
        }
        p.edit().putString("days", o.toString()).apply()
        CycleWidget.refresh(app)
    }

    val hasPin: Boolean get() = p.getString("ph", null) != null
    private fun h(pin: String, salt: String) =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }
    fun setPin(pin: String?) {
        if (pin == null) { p.edit().remove("ph").remove("ps").apply(); return }
        val salt = UUID.randomUUID().toString()
        p.edit().putString("ps", salt).putString("ph", h(pin, salt)).apply()
    }
    fun checkPin(pin: String) = h(pin, p.getString("ps", "")!!) == p.getString("ph", null)

    var cycleLen: Int
        get() = p.getInt("cl", 28)
        set(v) = p.edit().putInt("cl", v).apply()
    var periodLen: Int
        get() = p.getInt("pl", 5)
        set(v) = p.edit().putInt("pl", v).apply()
    /** Days before the predicted period to send a reminder. 0 = off. */
    var remindDays: Int
        get() = p.getInt("rd", 2)
        set(v) = p.edit().putInt("rd", v).apply()
}

data class Forecast(
    val starts: List<LocalDate>, val cycle: Int, val plen: Int,
    val next: LocalDate?, val pred: Set<LocalDate>, val fertile: Set<LocalDate>,
)

fun forecast(days: Map<LocalDate, Day>, defCycle: Int, defPlen: Int): Forecast {
    val set = days.filter { it.value.flow > 0 }.keys
    val starts = set.sorted().filter { it.minusDays(1) !in set }
    val runs = starts.map { s -> generateSequence(s) { it.plusDays(1) }.takeWhile { it in set }.count() }
    val lens = starts.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }.filter { it in 15..60 }
    val cycle = lens.takeLast(6).average().takeIf { !it.isNaN() }?.roundToInt() ?: defCycle
    val plen = runs.takeLast(6).average().takeIf { !it.isNaN() }?.roundToInt() ?: defPlen
    val last = starts.lastOrNull()
    val pred = mutableSetOf<LocalDate>()
    val fert = mutableSetOf<LocalDate>()
    if (last != null) for (k in 1..4) {
        val s = last.plusDays((cycle * k).toLong())
        for (i in 0 until plen) pred += s.plusDays(i.toLong())
        val ov = s.minusDays(14)
        for (i in -5..1) fert += ov.plusDays(i.toLong())
    }
    return Forecast(starts, cycle, plen, last?.plusDays(cycle.toLong()), pred, fert)
}

fun toCsv(days: Map<LocalDate, Day>): String = buildString {
    appendLine("date,flow,symptoms,note")
    days.toSortedMap().forEach { (d, v) ->
        appendLine("$d,${FLOW_NAMES[v.flow].lowercase()},\"${v.symptoms.joinToString("; ")}\",\"${v.note.replace("\"", "\"\"")}\"")
    }
}

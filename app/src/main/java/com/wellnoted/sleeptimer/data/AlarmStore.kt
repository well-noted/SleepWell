package com.wellnoted.sleeptimer.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import com.wellnoted.sleeptimer.sleep.AlarmEntry
import com.wellnoted.sleeptimer.sleep.AlarmSchedule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The user's wake-up alarms, kept as JSON in SharedPreferences. On first use it carries over the
 * single alarm from earlier versions (the old on/off switch, time and tone) as an every-day alarm.
 */
class AlarmStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("sleepwell_alarms", Context.MODE_PRIVATE)
    private val lock = Any()

    private val _alarms = MutableStateFlow(load(context))
    val alarms: StateFlow<List<AlarmEntry>> = _alarms.asStateFlow()

    fun get(id: Long): AlarmEntry? = _alarms.value.firstOrNull { it.id == id }

    /** Adds an alarm and returns it (with a fresh id). */
    fun add(hour: Int, minute: Int): AlarmEntry {
        val entry = AlarmEntry(id = nextId(), hour = hour, minute = minute)
        update { it + entry }
        return entry
    }

    fun change(id: Long, transform: (AlarmEntry) -> AlarmEntry) =
        update { list -> list.map { if (it.id == id) transform(it).copy(id = id) else it } }

    fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }

    /** Skips one ring of an alarm (see [AlarmSchedule.skip]). */
    fun skip(id: Long, trigger: Long) = change(id) { AlarmSchedule.skip(it, trigger) }

    private fun nextId(): Long {
        var id = System.currentTimeMillis()
        while (_alarms.value.any { it.id == id }) id++
        return id
    }

    private fun update(transform: (List<AlarmEntry>) -> List<AlarmEntry>) {
        synchronized(lock) {
            val next = transform(_alarms.value).sortedWith(compareBy({ it.hour }, { it.minute }, { it.id }))
            if (next == _alarms.value) return
            // commit(): the alarm path may read this from a fresh process moments later.
            prefs.edit(commit = true) { putString(KEY_ALARMS, encode(next)) }
            _alarms.value = next
        }
    }

    private fun load(context: Context): List<AlarmEntry> {
        val raw = prefs.getString(KEY_ALARMS, null)
        if (raw != null) return decode(raw)
        // First run of this version: keep the alarm the user already had.
        val old = TimerStore.get(context).settings.value
        val migrated = if (old.wakeAlarmEnabled) {
            listOf(AlarmEntry(id = 1, hour = old.wakeHour, minute = old.wakeMinute, toneUri = old.wakeToneUri))
        } else {
            emptyList()
        }
        prefs.edit(commit = true) { putString(KEY_ALARMS, encode(migrated)) }
        return migrated
    }

    private fun encode(list: List<AlarmEntry>): String = JSONArray(
        list.map { e ->
            JSONObject().apply {
                put("id", e.id)
                put("hour", e.hour)
                put("minute", e.minute)
                put("days", AlarmSchedule.daysToMask(e.days))
                put("enabled", e.enabled)
                put("label", e.label)
                e.toneUri?.let { put("tone", it) }
                put("skipped", e.skippedTrigger)
            }
        },
    ).toString()

    private fun decode(raw: String): List<AlarmEntry> = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            AlarmEntry(
                id = o.getLong("id"),
                hour = o.getInt("hour").coerceIn(0, 23),
                minute = o.getInt("minute").coerceIn(0, 59),
                days = AlarmSchedule.maskToDays(o.optInt("days", 127)),
                enabled = o.optBoolean("enabled", true),
                label = o.optString("label", ""),
                toneUri = if (o.has("tone")) o.getString("tone") else null,
                skippedTrigger = o.optLong("skipped", 0L),
            )
        }
    } catch (e: Exception) {
        Log.w(TAG, "Couldn't read alarms", e)
        emptyList()
    }

    companion object {
        private const val TAG = "AlarmStore"
        private const val KEY_ALARMS = "alarms"

        @Volatile
        private var instance: AlarmStore? = null

        fun get(context: Context): AlarmStore =
            instance ?: synchronized(this) {
                instance ?: AlarmStore(context.applicationContext).also { instance = it }
            }
    }
}

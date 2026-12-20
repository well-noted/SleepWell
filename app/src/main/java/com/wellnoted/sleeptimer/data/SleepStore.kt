package com.wellnoted.sleeptimer.data

import android.content.Context
import android.util.Log
import com.wellnoted.sleeptimer.sleep.SleepMath
import com.wellnoted.sleeptimer.sleep.SleepSession
import com.wellnoted.sleeptimer.sleep.WakeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Sleep history, kept in a small JSON file in the app's private storage (nothing leaves the
 * device). At most one session is open at a time. A few hundred nights is a few tens of KB, so
 * the whole list is rewritten on each change.
 */
class SleepStore private constructor(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)
    private val lock = Any()

    private val _sessions = MutableStateFlow(read())
    val sessions: StateFlow<List<SleepSession>> = _sessions.asStateFlow()

    val active: SleepSession? get() = _sessions.value.firstOrNull { it.isOpen }

    /** Opens a session at [startedAt], closing any session still open (e.g. never woken). */
    fun begin(startedAt: Long, timerMinutes: Int?) = update { list ->
        val closed = list.map { if (it.isOpen) closeWith(it, startedAt, WakeSource.SUPERSEDED) else it }
        closed.filterNot { it.startedAt == startedAt } + SleepSession(startedAt = startedAt, timerMinutes = timerMinutes)
    }

    /** Closes the open session. Returns it as closed, or null when none was open. */
    fun end(at: Long, source: WakeSource): SleepSession? {
        var result: SleepSession? = null
        update { list ->
            list.map {
                if (it.isOpen) closeWith(it, at, source).also { c -> result = c } else it
            }
        }
        return result
    }

    /** Records a phone pickup on the open session, ignoring ones too close to the previous. */
    fun recordPickup(at: Long) = update { list ->
        list.map {
            if (it.isOpen && SleepMath.shouldRecordPickup(it, at)) it.copy(pickups = it.pickups + at) else it
        }
    }

    /** Counts a snooze of the wake-up alarm against the open session. */
    fun recordSnooze() = update { list -> list.map { if (it.isOpen) it.copy(snoozes = it.snoozes + 1) else it } }

    /** Closes an open session that has been forgotten for longer than [SleepMath.MAX_SESSION_MS]. */
    fun closeStale(now: Long) = update { list ->
        list.map {
            if (it.isOpen && now - it.startedAt > SleepMath.MAX_SESSION_MS) {
                closeWith(it, it.startedAt + SleepMath.MAX_SESSION_MS, WakeSource.TIMEOUT)
            } else {
                it
            }
        }
    }

    fun delete(startedAt: Long) = update { list -> list.filterNot { it.startedAt == startedAt } }

    fun clear() = update { emptyList() }

    /** Why a manually added or edited session was rejected. */
    enum class SaveError { END_BEFORE_START, IN_FUTURE, TOO_LONG, OVERLAP }

    /** Adds a finished session. Returns null on success, or the reason it was rejected. */
    fun add(session: SleepSession, now: Long = System.currentTimeMillis()): SaveError? =
        save(null, session, now)

    /**
     * Replaces the session that began at [oldStartedAt] with [newSession], keeping its identity
     * rules: the id is the start time, so a changed start simply removes the old one.
     */
    fun replace(oldStartedAt: Long, newSession: SleepSession, now: Long = System.currentTimeMillis()): SaveError? =
        save(oldStartedAt, newSession, now)

    private fun save(oldStartedAt: Long?, s: SleepSession, now: Long): SaveError? = synchronized(lock) {
        val end = s.endedAt ?: return@synchronized SaveError.END_BEFORE_START
        if (end <= s.startedAt) return@synchronized SaveError.END_BEFORE_START
        if (end > now) return@synchronized SaveError.IN_FUTURE
        if (end - s.startedAt > SleepMath.MAX_SESSION_MS) return@synchronized SaveError.TOO_LONG
        val others = _sessions.value.filterNot { it.startedAt == oldStartedAt }
        // The open session counts as running up to now and beyond; same start also counts as a duplicate.
        val clash = others.any { o ->
            o.startedAt == s.startedAt || (s.startedAt < (o.endedAt ?: Long.MAX_VALUE) && o.startedAt < end)
        }
        if (clash) return@synchronized SaveError.OVERLAP
        val after = (others + s).sortedBy { it.startedAt }
        write(after)
        _sessions.value = after
        null
    }

    private fun closeWith(s: SleepSession, at: Long, source: WakeSource) =
        s.copy(endedAt = maxOf(at, s.startedAt), wakeSource = source)

    private fun update(transform: (List<SleepSession>) -> List<SleepSession>) {
        synchronized(lock) {
            val before = _sessions.value
            val after = transform(before).sortedBy { it.startedAt }
            if (after == before) return
            write(after)
            _sessions.value = after
        }
    }

    private fun read(): List<SleepSession> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }.sortedBy { it.startedAt }
        } catch (e: Exception) {
            // A corrupt file shouldn't stop the app; keep it aside for inspection and start fresh.
            Log.w(TAG, "Couldn't read sleep history", e)
            runCatching { file.renameTo(File(file.parentFile, "$FILE_NAME.corrupt")) }
            emptyList()
        }
    }

    /** Writes via a temp file so a crash mid-write can't leave a half-written history. */
    private fun write(list: List<SleepSession>) {
        val tmp = File(file.parentFile, "$FILE_NAME.tmp")
        try {
            tmp.writeText(JSONArray(list.map(::toJson)).toString())
            if (!tmp.renameTo(file)) {
                file.delete()
                if (!tmp.renameTo(file)) Log.w(TAG, "Couldn't save sleep history")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save sleep history", e)
        }
    }

    private fun toJson(s: SleepSession) = JSONObject().apply {
        put("startedAt", s.startedAt)
        s.endedAt?.let { put("endedAt", it) }
        s.wakeSource?.let { put("wakeSource", it.name) }
        s.timerMinutes?.let { put("timerMinutes", it) }
        put("pickups", JSONArray(s.pickups))
        put("snoozes", s.snoozes)
    }

    private fun fromJson(o: JSONObject): SleepSession {
        val pickups = o.optJSONArray("pickups")
        return SleepSession(
            startedAt = o.getLong("startedAt"),
            endedAt = if (o.has("endedAt")) o.getLong("endedAt") else null,
            wakeSource = o.optString("wakeSource").takeIf { it.isNotEmpty() }
                ?.let { name -> WakeSource.entries.firstOrNull { it.name == name } },
            timerMinutes = if (o.has("timerMinutes")) o.getInt("timerMinutes") else null,
            pickups = pickups?.let { a -> (0 until a.length()).map { a.getLong(it) } }.orEmpty(),
            snoozes = o.optInt("snoozes", 0),
        )
    }

    companion object {
        private const val TAG = "SleepStore"
        private const val FILE_NAME = "sleep_sessions.json"

        @Volatile
        private var instance: SleepStore? = null

        fun get(context: Context): SleepStore =
            instance ?: synchronized(this) {
                instance ?: SleepStore(context.applicationContext).also { instance = it }
            }
    }
}

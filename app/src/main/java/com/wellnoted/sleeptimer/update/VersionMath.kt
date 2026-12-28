package com.wellnoted.sleeptimer.update

/** Compares release tags such as `v1.2` with the installed version name such as `1.1`. */
object VersionMath {
    private const val DAY_MS = 24 * 60 * 60_000L

    /** True if [tag] is a later version than [installed]. A tag that isn't a plain version number never is. */
    fun isNewer(tag: String, installed: String): Boolean {
        val new = parse(tag) ?: return false
        val old = parse(installed) ?: return false
        for (i in 0 until maxOf(new.size, old.size)) {
            val a = new.getOrElse(i) { 0 }
            val b = old.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** At most one automatic check a day; a clock that was set back doesn't postpone it. */
    fun isDue(lastCheck: Long, now: Long): Boolean = now - lastCheck >= DAY_MS || now < lastCheck

    private fun parse(version: String): List<Int>? {
        val parts = version.removePrefix("v").split('.').map { it.toIntOrNull() }
        return if (parts.any { it == null }) null else parts.filterNotNull()
    }
}

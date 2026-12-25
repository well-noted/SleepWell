package com.wellnoted.sleeptimer.sleep

/**
 * The `sleepwell://night/<id>` link other apps use to open one night's details. The id is the
 * session's [SleepSession.id] (its start time in epoch ms), as given in the JSON export.
 */
object NightLink {
    const val SCHEME = "sleepwell"
    const val HOST = "night"
    private const val PREFIX = "$SCHEME://$HOST/"

    fun uriFor(id: Long): String = "$PREFIX$id"

    /** The session id in [uri], or null if it isn't a well-formed night link. */
    fun idFrom(uri: String?): Long? {
        if (uri == null || !uri.startsWith(PREFIX)) return null
        val digits = uri.substring(PREFIX.length).removeSuffix("/")
        if (digits.isEmpty() || digits.length > 18 || !digits.all { it in '0'..'9' }) return null
        return digits.toLong()
    }
}

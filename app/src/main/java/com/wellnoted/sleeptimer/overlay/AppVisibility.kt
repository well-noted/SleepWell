package com.wellnoted.sleeptimer.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether any SleepWell screen is on show. The overlay companion only appears while this is false. */
object AppVisibility {
    private var started = 0
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun onActivityStarted() {
        started += 1
        _visible.value = true
    }

    fun onActivityStopped() {
        started = (started - 1).coerceAtLeast(0)
        _visible.value = started > 0
    }
}

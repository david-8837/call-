package com.callboost.android.core.logging

import com.callboost.android.core.common.TimeFormatter
import com.callboost.android.data.models.DiagnosticEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * Privacy-preserving ring-buffer diagnostic logger.
 * Never logs personal phone numbers, contact names, or notification message text.
 */
object DiagnosticLogger {
    private const val MAX_EVENTS = 120
    private val idCounter = AtomicLong(1L)

    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    fun log(subsystem: String, message: String, isWarningOrError: Boolean = false) {
        val now = System.currentTimeMillis()
        val entry = DiagnosticEvent(
            id = idCounter.getAndIncrement(),
            timestampMs = now,
            formattedTime = TimeFormatter.formatTimestamp(now),
            subsystem = subsystem,
            message = message,
            isWarningOrError = isWarningOrError
        )
        _events.update { current ->
            (listOf(entry) + current).take(MAX_EVENTS)
        }
    }

    fun clear() {
        _events.value = emptyList()
        log("SYSTEM", "Diagnostic event buffer cleared by user.")
    }
}

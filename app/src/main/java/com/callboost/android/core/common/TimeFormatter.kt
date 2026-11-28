package com.callboost.android.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun formatTimestamp(epochMs: Long = System.currentTimeMillis()): String {
        return synchronized(timeFormat) {
            timeFormat.format(Date(epochMs))
        }
    }

    fun formatDurationSeconds(durationSeconds: Long): String {
        val mins = durationSeconds / 60
        val secs = durationSeconds % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

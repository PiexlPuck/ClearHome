package com.seniorenlauncher.util

import androidx.compose.runtime.compositionLocalOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LocalUse24HourTime = compositionLocalOf { true }

object TimeFormatHelper {

    fun to12Hour(hour24: Int): Int {
        val h = ((hour24 % 24) + 24) % 24
        return when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
    }

    fun to24Hour(hour12: Int, isPm: Boolean): Int {
        val h = hour12.coerceIn(1, 12)
        return when {
            isPm && h == 12 -> 12
            isPm -> h + 12
            !isPm && h == 12 -> 0
            else -> h
        }
    }

    fun formatTime(date: Date, use24Hour: Boolean, locale: Locale = Str.locale()): String {
        return if (use24Hour) {
            SimpleDateFormat("HH:mm", locale).format(date)
        } else {
            SimpleDateFormat("h:mm a", Locale.US).format(date)
        }
    }

    fun formatTime(timestamp: Long, use24Hour: Boolean, locale: Locale = Str.locale()): String {
        return formatTime(Date(timestamp), use24Hour, locale)
    }

    fun formatTimeParts(date: Date, use24Hour: Boolean, locale: Locale = Str.locale()): Pair<String, String?> {
        return if (use24Hour) {
            SimpleDateFormat("HH:mm", locale).format(date) to null
        } else {
            SimpleDateFormat("h:mm", Locale.US).format(date) to SimpleDateFormat("a", Locale.US).format(date)
        }
    }

    fun formatHourMinute(hour24: Int, minute: Int, use24Hour: Boolean): String {
        return if (use24Hour) {
            String.format(Locale.getDefault(), "%02d:%02d", hour24, minute)
        } else {
            String.format(Locale.US, "%d:%02d %s", to12Hour(hour24), minute, if (hour24 >= 12) "PM" else "AM")
        }
    }

    fun formatDateTime(
        timestamp: Long,
        datePattern: String,
        use24Hour: Boolean,
        separator: String = " ",
        locale: Locale = Str.locale()
    ): String {
        return SimpleDateFormat(datePattern, locale).format(Date(timestamp)) +
            separator +
            formatTime(timestamp, use24Hour, locale)
    }

    fun formatStoredTimeString(time24: String, use24Hour: Boolean): String {
        if (use24Hour) return time24
        return time24.split(",").joinToString(", ") { raw ->
            val token = raw.trim()
            val parts = token.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()
            val m = parts.getOrNull(1)?.toIntOrNull()
            if (parts.size == 2 && h != null && m != null && h in 0..23 && m in 0..59) {
                formatHourMinute(h, m, false)
            } else {
                token
            }
        }
    }
}

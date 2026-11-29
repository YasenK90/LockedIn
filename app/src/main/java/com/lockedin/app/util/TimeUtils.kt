package com.lockedin.app.util

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

object TimeUtils {

    /** "23:14" or "1:02:33" */
    fun fmtCountdown(ms: Long): String {
        val total = ms.coerceAtLeast(0) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    /** "45m", "2h 15m" */
    fun fmtMinutes(min: Long): String = when {
        min >= 60 -> String.format(Locale.US, "%dh %dm", min / 60, min % 60)
        else -> "${min}m"
    }

    fun startOfDayMs(date: LocalDate = LocalDate.now()): Long =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun daysAgoStartMs(days: Long): Long = startOfDayMs(LocalDate.now().minusDays(days))

    fun dayNames(mask: Int): String {
        if (mask == 0b0011111) return "Weekdays"
        if (mask == 0b1100000) return "Weekends"
        if (mask == 0b1111111) return "Every day"
        val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return (0..6).filter { (mask shr it) and 1 == 1 }
            .map { names[it] }
            .joinToString(", ")
            .ifEmpty { "No days" }
    }

    fun fmtTimeOfDay(minuteOfDay: Int): String {
        val h = minuteOfDay / 60
        val m = minuteOfDay % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }
}

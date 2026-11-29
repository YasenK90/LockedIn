package com.lockedin.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val mode: String, // BlockingState.MODE_ALWAYS | MODE_SESSIONS
    val addedAt: Long,
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val endedAt: Long,
    val plannedMinutes: Int,
    val focusMinutes: Int,
    val type: String, // QUICK | POMODORO
    val completed: Boolean,
    val distractions: Int,
    val xpEarned: Int,
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val daysMask: Int, // bit 0 = Monday ... bit 6 = Sunday
    val startMinute: Int, // minute of day
    val endMinute: Int, // minute of day; may wrap past midnight
    val enabled: Boolean,
) {
    fun covers(now: LocalDateTime): Boolean {
        if (!enabled) return false
        val dow = now.dayOfWeek.value - 1
        if ((daysMask shr dow) and 1 != 1) return false
        val m = now.hour * 60 + now.minute
        return if (startMinute < endMinute) {
            m in startMinute until endMinute
        } else {
            m >= startMinute || m < endMinute
        }
    }

    /** Wall-clock end of the window that is (or was) covering [now]. */
    fun endInstantFor(now: LocalDateTime): Instant {
        val today = now.toLocalDate()
        val date = if (endMinute <= startMinute) today.plusDays(1) else today
        return date.atStartOfDay(ZoneId.systemDefault()).toInstant()
            .plusSeconds(endMinute * 60L)
    }

    fun coversDay(now: LocalDateTime = LocalDateTime.now()): Boolean {
        val dow = now.dayOfWeek.value - 1
        return (daysMask shr dow) and 1 == 1
    }
}

@Entity(tableName = "blocked_attempts")
data class BlockedAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val at: Long,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val unlockedAt: Long,
)

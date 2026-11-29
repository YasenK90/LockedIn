package com.lockedin.app.data

import com.lockedin.app.core.BlockingState
import com.lockedin.app.data.db.AppDatabase
import com.lockedin.app.data.db.BlockedAppEntity
import com.lockedin.app.data.db.BlockedAttemptEntity
import com.lockedin.app.data.db.FocusSessionEntity
import com.lockedin.app.data.db.ScheduleEntity
import com.lockedin.app.gamification.Gamification
import com.lockedin.app.gamification.LifetimeStats
import com.lockedin.app.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class SessionAward(
    val xpEarned: Int,
    val totalXp: Long,
    val level: Int,
    val unlocked: List<String>,
)

object Repo {
    private lateinit var db: AppDatabase
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: android.content.Context) {
        db = AppDatabase.build(context)
    }

    val blockedAppsFlow get() = db.blockedAppDao().all()
    val schedulesFlow get() = db.scheduleDao().all()
    val recentSessionsFlow get() = db.focusSessionDao().recent(15)
    val achievementsFlow get() = db.achievementDao().all()

    // ---------- blocked apps ----------

    suspend fun blockedSnapshot(): List<BlockedAppEntity> = db.blockedAppDao().allOnce()

    suspend fun refreshBlockedIntoMemory() {
        BlockingState.blockedApps =
            db.blockedAppDao().allOnce().associate { it.packageName to it.mode }
    }

    suspend fun setAppBlocked(pkg: String, name: String, mode: String) {
        db.blockedAppDao().upsert(
            BlockedAppEntity(packageName = pkg, appName = name, mode = mode, addedAt = System.currentTimeMillis())
        )
        refreshBlockedIntoMemory()
    }

    suspend fun removeAppBlocked(pkg: String) {
        db.blockedAppDao().delete(pkg)
        refreshBlockedIntoMemory()
    }

    // ---------- blocked attempts ----------

    suspend fun recordAttempt(pkg: String, appName: String) {
        db.blockedAttemptDao().insert(
            BlockedAttemptEntity(packageName = pkg, appName = appName, at = System.currentTimeMillis())
        )
        if (BlockingState.workActive()) {
            BlockingState.distractions = StateStore.bumpDistractions()
        }
        scope.launch { syncAchievements() }
    }

    suspend fun attemptsSince(since: Long): Int = db.blockedAttemptDao().countSince(since)

    suspend fun topBlockedApps(since: Long, limit: Int) = db.blockedAttemptDao().topSince(since, limit)

    // ---------- schedules ----------

    suspend fun evaluateSchedules() {
        val now = LocalDateTime.now()
        val active = db.scheduleDao().allOnce().firstOrNull { it.covers(now) }
        if (active != null) {
            val endMs = active.endInstantFor(now).toEpochMilli()
            if (BlockingState.activeScheduleId != active.id || BlockingState.scheduleEndMs != endMs) {
                BlockingState.activeScheduleId = active.id
                BlockingState.scheduleEndMs = endMs
                StateStore.persistSchedule(active.id, endMs)
            }
        } else if (BlockingState.activeScheduleId != 0L || BlockingState.scheduleEndMs != 0L) {
            BlockingState.clearSchedule()
            StateStore.persistSchedule(0L, 0L)
        }
    }

    suspend fun scheduleById(id: Long): ScheduleEntity? = db.scheduleDao().byId(id)

    suspend fun saveSchedule(s: ScheduleEntity): Long = db.scheduleDao().upsert(s)

    suspend fun deleteSchedule(id: Long) = db.scheduleDao().delete(id)

    // ---------- sessions ----------

    suspend fun beginSession(type: String, plannedMinutes: Int, firstPhaseMinutes: Int) {
        val now = System.currentTimeMillis()
        val sessionEnd =
            if (type == BlockingState.TYPE_QUICK) now + plannedMinutes * 60_000L else 0L
        BlockingState.sessionActive = true
        BlockingState.sessionType = type
        BlockingState.plannedMinutes = plannedMinutes
        BlockingState.startedAtMs = now
        BlockingState.sessionEndMs = sessionEnd
        BlockingState.phase = BlockingState.PHASE_WORK
        BlockingState.phaseEndMs = now + firstPhaseMinutes * 60_000L
        BlockingState.phaseStartMs = now
        BlockingState.pomodoroRound = 1
        BlockingState.accumulatedWorkMs = 0L
        BlockingState.distractions = 0
        BlockingState.graceUntilMs = 0L
        StateStore.persistSessionStart(type, plannedMinutes, now, sessionEnd, BlockingState.phaseEndMs)
        syncAchievementsAsync()
    }

    /**
     * Writes the finished session, awards XP / streak progress, unlocks
     * achievements and clears the live session state.
     */
    suspend fun finishSession(completed: Boolean): SessionAward {
        val now = System.currentTimeMillis()
        val focusMinutes = (BlockingState.accumulatedWorkMs / 60_000L).toInt()
        val entity = FocusSessionEntity(
            startedAt = BlockingState.startedAtMs,
            endedAt = now,
            plannedMinutes = BlockingState.plannedMinutes,
            focusMinutes = focusMinutes,
            type = BlockingState.sessionType,
            completed = completed,
            distractions = BlockingState.distractions,
            xpEarned = 0,
        )
        val xp = Gamification.xpAward(completed, focusMinutes, entity.distractions)
        db.focusSessionDao().insert(entity.copy(xpEarned = xp))
        val newTotal = StateStore.addXp(xp)
        StateStore.bumpStreak(LocalDate.now().toEpochDay())
        BlockingState.clearSession()
        StateStore.clearSession()
        val unlocked = syncAchievements()
        return SessionAward(xp, newTotal, Gamification.levelInfo(newTotal).level, unlocked)
    }

    // ---------- gamification ----------

    suspend fun lifetimeStats(): LifetimeStats {
        val sessions = db.focusSessionDao().all()
        val completed = sessions.filter { it.completed }
        val todayStart = TimeUtils.startOfDayMs()
        val progress = StateStore.currentProgress()
        val zone = ZoneId.systemDefault()
        return LifetimeStats(
            totalSessions = sessions.size,
            completedSessions = completed.size,
            totalMinutes = sessions.sumOf { it.focusMinutes.toLong() }.toInt(),
            streak = displayStreak(progress),
            todayAttempts = db.blockedAttemptDao().countSince(todayStart),
            totalAttempts = db.blockedAttemptDao().total(),
            longestSessionMinutes = completed.maxOfOrNull { it.focusMinutes } ?: 0,
            zeroDistractionSessions = completed.count { it.distractions == 0 && it.focusMinutes >= 25 },
            fullPomodoros = completed.count { it.type == BlockingState.TYPE_POMODORO },
            nightSessions = completed.count {
                val h = Instant.ofEpochMilli(it.startedAt).atZone(zone).hour
                h >= 22 || h < 5
            },
            focusTodayMinutes = completed.filter { it.startedAt >= todayStart }
                .sumOf { it.focusMinutes.toLong() }.toInt(),
            totalXp = progress.totalXp,
        )
    }

    private fun displayStreak(progress: Progress): Int {
        val today = LocalDate.now().toEpochDay()
        return if (progress.lastFocusDay >= today - 1) progress.streak else 0
    }

    suspend fun syncAchievements(): List<String> {
        val stats = lifetimeStats()
        val unlocked = db.achievementDao().allOnce().map { it.id }.toSet()
        val news = Gamification.newlyUnlocked(stats, unlocked)
        val titles = mutableListOf<String>()
        for (def in news) {
            db.achievementDao().insert(
                com.lockedin.app.data.db.AchievementEntity(def.id, System.currentTimeMillis())
            )
            titles.add(def.title)
        }
        return titles
    }

    fun syncAchievementsAsync() = scope.launch { syncAchievements() }

    suspend fun unlockedAchievementIds(): Set<String> =
        db.achievementDao().allOnce().map { it.id }.toSet()
}

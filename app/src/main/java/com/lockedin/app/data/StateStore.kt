package com.lockedin.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lockedin.app.core.BlockingState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.dataStore by preferencesDataStore(name = "lockedin_state")

data class Settings(
    val strictMode: Boolean = true,
    val flipMode: Boolean = false,
    val workMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val roundsPerCycle: Int = 4,
    val quotesEnabled: Boolean = true,
    val blockStyle: String = "COUNTDOWN", // COUNTDOWN | QUOTE | BREATH
    val keepScreenOn: Boolean = false,
)

class Progress(val totalXp: Long = 0, val streak: Int = 0, val lastFocusDay: Long = 0)

/**
 * DataStore-backed persistence for session/schedule/settings/progress state.
 * Mirrors values into [BlockingState] so services can decide without I/O.
 */
object StateStore {
    private object K {
        val SESSION_ACTIVE = booleanPreferencesKey("session_active")
        val SESSION_END = longPreferencesKey("session_end_ms")
        val PHASE_END = longPreferencesKey("phase_end_ms")
        val PHASE_START = longPreferencesKey("phase_start_ms")
        val PHASE = stringPreferencesKey("phase")
        val SESSION_TYPE = stringPreferencesKey("session_type")
        val PLANNED_MIN = intPreferencesKey("planned_min")
        val STARTED_AT = longPreferencesKey("started_at_ms")
        val ROUND = intPreferencesKey("round")
        val ACCUM_WORK = longPreferencesKey("accum_work_ms")
        val DISTRACTIONS = intPreferencesKey("distractions")
        val GRACE_UNTIL = longPreferencesKey("grace_until_ms")
        val LAST_GRACE = longPreferencesKey("last_grace_ms")
        val SCHEDULE_ID = longPreferencesKey("schedule_id")
        val SCHEDULE_END = longPreferencesKey("schedule_end_ms")
        val TOTAL_XP = longPreferencesKey("total_xp")
        val STREAK = intPreferencesKey("streak")
        val LAST_FOCUS_DAY = longPreferencesKey("last_focus_day")

        val STRICT = booleanPreferencesKey("strict_mode")
        val FLIP = booleanPreferencesKey("flip_mode")
        val WORK_MIN = intPreferencesKey("work_min")
        val SHORT_MIN = intPreferencesKey("short_break_min")
        val LONG_MIN = intPreferencesKey("long_break_min")
        val ROUNDS = intPreferencesKey("rounds_per_cycle")
        val QUOTES = booleanPreferencesKey("quotes_enabled")
        val BLOCK_STYLE = stringPreferencesKey("block_style")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    }

    private lateinit var ctx: Context
    fun init(context: Context) {
        ctx = context.applicationContext
    }

    private val store get() = ctx.dataStore

    data class Snapshot(
        val sessionActive: Boolean,
        val sessionEndMs: Long,
        val phaseEndMs: Long,
        val phaseStartMs: Long,
        val phase: String,
        val sessionType: String,
        val plannedMinutes: Int,
        val startedAtMs: Long,
        val pomodoroRound: Int,
        val accumulatedWorkMs: Long,
        val distractions: Int,
        val graceUntilMs: Long,
        val lastGraceMs: Long,
        val activeScheduleId: Long,
        val scheduleEndMs: Long,
    )

    suspend fun snapshot(): Snapshot {
        val p = store.data.first()
        return Snapshot(
            sessionActive = p[K.SESSION_ACTIVE] ?: false,
            sessionEndMs = p[K.SESSION_END] ?: 0L,
            phaseEndMs = p[K.PHASE_END] ?: 0L,
            phaseStartMs = p[K.PHASE_START] ?: 0L,
            phase = p[K.PHASE] ?: BlockingState.PHASE_WORK,
            sessionType = p[K.SESSION_TYPE] ?: BlockingState.TYPE_QUICK,
            plannedMinutes = p[K.PLANNED_MIN] ?: 0,
            startedAtMs = p[K.STARTED_AT] ?: 0L,
            pomodoroRound = p[K.ROUND] ?: 1,
            accumulatedWorkMs = p[K.ACCUM_WORK] ?: 0L,
            distractions = p[K.DISTRACTIONS] ?: 0,
            graceUntilMs = p[K.GRACE_UNTIL] ?: 0L,
            lastGraceMs = p[K.LAST_GRACE] ?: 0L,
            activeScheduleId = p[K.SCHEDULE_ID] ?: 0L,
            scheduleEndMs = p[K.SCHEDULE_END] ?: 0L,
        )
    }

    fun applyToMemory(s: Snapshot) {
        BlockingState.sessionActive = s.sessionActive
        BlockingState.sessionEndMs = s.sessionEndMs
        BlockingState.phaseEndMs = s.phaseEndMs
        BlockingState.phaseStartMs = s.phaseStartMs
        BlockingState.phase = s.phase
        BlockingState.sessionType = s.sessionType
        BlockingState.plannedMinutes = s.plannedMinutes
        BlockingState.startedAtMs = s.startedAtMs
        BlockingState.pomodoroRound = s.pomodoroRound
        BlockingState.accumulatedWorkMs = s.accumulatedWorkMs
        BlockingState.distractions = s.distractions
        BlockingState.graceUntilMs = s.graceUntilMs
        BlockingState.lastGraceMs = s.lastGraceMs
        BlockingState.activeScheduleId = s.activeScheduleId
        BlockingState.scheduleEndMs = s.scheduleEndMs
    }

    suspend fun loadIntoMemory() = applyToMemory(snapshot())

    fun loadIntoMemorySync() = runBlocking { loadIntoMemory() }

    /** Stale sessions (process died / reboot) that can never finish are cleared. */
    suspend fun loadIntoMemorySanitized(): Snapshot {
        val s = snapshot()
        val now = System.currentTimeMillis()
        val stale = s.sessionActive && s.sessionEndMs != 0L && now >= s.sessionEndMs
        if (stale) {
            clearSession()
            return snapshot()
        }
        return s
    }

    suspend fun persistSessionStart(
        type: String,
        plannedMinutes: Int,
        startedAt: Long,
        sessionEndMs: Long,
        firstPhaseEndMs: Long,
    ) {
        store.edit { p ->
            p[K.SESSION_ACTIVE] = true
            p[K.SESSION_TYPE] = type
            p[K.PLANNED_MIN] = plannedMinutes
            p[K.STARTED_AT] = startedAt
            p[K.SESSION_END] = sessionEndMs
            p[K.PHASE_END] = firstPhaseEndMs
            p[K.PHASE_START] = startedAt
            p[K.PHASE] = BlockingState.PHASE_WORK
            p[K.ROUND] = 1
            p[K.ACCUM_WORK] = 0L
            p[K.DISTRACTIONS] = 0
        }
    }

    suspend fun persistPhase(phase: String, phaseEndMs: Long, phaseStartMs: Long, round: Int) {
        store.edit { p ->
            p[K.PHASE] = phase
            p[K.PHASE_END] = phaseEndMs
            p[K.PHASE_START] = phaseStartMs
            p[K.ROUND] = round
        }
    }

    suspend fun clearSession() {
        store.edit { p ->
            p[K.SESSION_ACTIVE] = false
            p[K.SESSION_END] = 0L
            p[K.PHASE_END] = 0L
            p[K.ACCUM_WORK] = 0L
            p[K.DISTRACTIONS] = 0
        }
    }

    suspend fun persistAccumWork(ms: Long) {
        store.edit { it[K.ACCUM_WORK] = ms }
    }

    suspend fun bumpDistractions(): Int {
        val n = (store.data.first()[K.DISTRACTIONS] ?: 0) + 1
        store.edit { it[K.DISTRACTIONS] = n }
        return n
    }

    suspend fun persistSchedule(id: Long, endMs: Long) {
        store.edit { p ->
            p[K.SCHEDULE_ID] = id
            p[K.SCHEDULE_END] = endMs
        }
    }

    suspend fun persistGrace(untilMs: Long, lastMs: Long) {
        store.edit { p ->
            p[K.GRACE_UNTIL] = untilMs
            p[K.LAST_GRACE] = lastMs
        }
    }

    // ---------- settings ----------

    fun settingsFlow(): Flow<Settings> = store.data.map { p ->
        Settings(
            strictMode = p[K.STRICT] ?: true,
            flipMode = p[K.FLIP] ?: false,
            workMinutes = p[K.WORK_MIN] ?: 25,
            shortBreakMinutes = p[K.SHORT_MIN] ?: 5,
            longBreakMinutes = p[K.LONG_MIN] ?: 15,
            roundsPerCycle = p[K.ROUNDS] ?: 4,
            quotesEnabled = p[K.QUOTES] ?: true,
            blockStyle = p[K.BLOCK_STYLE] ?: "COUNTDOWN",
            keepScreenOn = p[K.KEEP_SCREEN_ON] ?: false,
        )
    }

    suspend fun currentSettings(): Settings = settingsFlow().first()

    suspend fun saveSettings(s: Settings) {
        store.edit { p ->
            p[K.STRICT] = s.strictMode
            p[K.FLIP] = s.flipMode
            p[K.WORK_MIN] = s.workMinutes
            p[K.SHORT_MIN] = s.shortBreakMinutes
            p[K.LONG_MIN] = s.longBreakMinutes
            p[K.ROUNDS] = s.roundsPerCycle
            p[K.QUOTES] = s.quotesEnabled
            p[K.BLOCK_STYLE] = s.blockStyle
            p[K.KEEP_SCREEN_ON] = s.keepScreenOn
        }
    }

    // ---------- gamification progress ----------

    fun progressFlow(): Flow<Progress> = store.data.map { p ->
        Progress(
            totalXp = p[K.TOTAL_XP] ?: 0L,
            streak = p[K.STREAK] ?: 0,
            lastFocusDay = p[K.LAST_FOCUS_DAY] ?: 0L,
        )
    }

    suspend fun currentProgress(): Progress = progressFlow().first()

    suspend fun addXp(amount: Int): Long {
        val next = (store.data.first()[K.TOTAL_XP] ?: 0L) + amount
        store.edit { it[K.TOTAL_XP] = next }
        return next
    }

    suspend fun bumpStreak(todayEpochDay: Long): Int {
        val p = store.data.first()
        val last = p[K.LAST_FOCUS_DAY] ?: 0L
        val streak = when (last) {
            todayEpochDay -> (p[K.STREAK] ?: 1).coerceAtLeast(1)
            todayEpochDay - 1 -> (p[K.STREAK] ?: 0) + 1
            else -> 1
        }
        store.edit { it[K.STREAK] = streak; it[K.LAST_FOCUS_DAY] = todayEpochDay }
        return streak
    }
}

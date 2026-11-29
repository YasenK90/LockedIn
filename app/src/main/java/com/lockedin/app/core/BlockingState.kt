package com.lockedin.app.core

/**
 * Process-wide, in-memory snapshot of what the blocking engine needs to make
 * instant decisions from the accessibility service (hot path — no I/O here).
 * Source of truth is Room (blocked apps) + DataStore (session/schedule state),
 * mirrored into this object by [com.lockedin.app.data.StateStore].
 */
object BlockingState {
    const val PHASE_WORK = "WORK"
    const val PHASE_SHORT_BREAK = "SHORT_BREAK"
    const val PHASE_LONG_BREAK = "LONG_BREAK"

    const val MODE_ALWAYS = "ALWAYS" // blocked 24/7
    const val MODE_SESSIONS = "SESSIONS" // blocked during sessions + schedule windows

    const val TYPE_QUICK = "QUICK"
    const val TYPE_POMODORO = "POMODORO"

    // --- active session ---
    @Volatile var sessionActive: Boolean = false
    @Volatile var sessionEndMs: Long = 0L // 0 = open-ended (pomodoro)
    @Volatile var phaseEndMs: Long = 0L
    @Volatile var phaseStartMs: Long = 0L
    @Volatile var phase: String = PHASE_WORK
    @Volatile var sessionType: String = TYPE_QUICK
    @Volatile var plannedMinutes: Int = 0
    @Volatile var startedAtMs: Long = 0L
    @Volatile var pomodoroRound: Int = 1
    @Volatile var accumulatedWorkMs: Long = 0L
    @Volatile var distractions: Int = 0

    // --- anti-frustration grace ("I really need this") ---
    @Volatile var graceUntilMs: Long = 0L
    @Volatile var lastGraceMs: Long = 0L

    // --- schedule window ---
    @Volatile var activeScheduleId: Long = 0L
    @Volatile var scheduleEndMs: Long = 0L

    // --- pkg -> MODE_ALWAYS / MODE_SESSIONS ---
    @Volatile var blockedApps: Map<String, String> = emptyMap()

    // --- last foreground package seen by the accessibility service ---
    @Volatile var lastForegroundPkg: String? = null

    fun workActive(now: Long = System.currentTimeMillis()): Boolean =
        sessionActive && phase == PHASE_WORK && now < phaseEndMs

    fun scheduleActive(now: Long = System.currentTimeMillis()): Boolean =
        activeScheduleId != 0L && now < scheduleEndMs

    /** True when a focus window (timer work phase or schedule) is in effect. */
    fun lockActive(now: Long = System.currentTimeMillis()): Boolean =
        workActive(now) || scheduleActive(now)

    fun shouldBlock(pkg: String?, now: Long = System.currentTimeMillis()): Boolean {
        if (pkg.isNullOrBlank()) return false
        if (now < graceUntilMs) return false
        return when (blockedApps[pkg]) {
            MODE_ALWAYS -> true
            MODE_SESSIONS -> lockActive(now)
            else -> false
        }
    }

    fun remainingPhaseMs(now: Long = System.currentTimeMillis()): Long =
        (phaseEndMs - now).coerceAtLeast(0L)

    fun remainingScheduleMs(now: Long = System.currentTimeMillis()): Long =
        (scheduleEndMs - now).coerceAtLeast(0L)

    fun clearSession() {
        sessionActive = false
        sessionEndMs = 0L
        phaseEndMs = 0L
        phaseStartMs = 0L
        phase = PHASE_WORK
        sessionType = TYPE_QUICK
        plannedMinutes = 0
        startedAtMs = 0L
        pomodoroRound = 1
        accumulatedWorkMs = 0L
        distractions = 0
    }

    fun clearSchedule() {
        activeScheduleId = 0L
        scheduleEndMs = 0L
    }
}

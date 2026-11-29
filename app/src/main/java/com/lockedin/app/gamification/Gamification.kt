package com.lockedin.app.gamification

data class LevelInfo(val level: Int, val xpIntoLevel: Long, val xpForNextLevel: Long)

data class LifetimeStats(
    val totalSessions: Int,
    val completedSessions: Int,
    val totalMinutes: Int,
    val streak: Int,
    val todayAttempts: Int,
    val totalAttempts: Int,
    val longestSessionMinutes: Int,
    val zeroDistractionSessions: Int,
    val fullPomodoros: Int,
    val nightSessions: Int,
    val focusTodayMinutes: Int,
    val totalXp: Long,
)

object Gamification {
    const val COMPLETE_BONUS = 50
    const val ZERO_DISTRACTION_BONUS = 10

    /** 1 XP per focused minute + bonuses. */
    fun xpAward(completed: Boolean, focusMinutes: Int, distractions: Int): Int {
        var xp = focusMinutes.coerceAtLeast(0)
        if (completed) xp += COMPLETE_BONUS
        if (distractions == 0 && focusMinutes > 0) xp += ZERO_DISTRACTION_BONUS
        return xp
    }

    fun levelInfo(totalXp: Long): LevelInfo {
        var level = 1
        var remaining = totalXp.coerceAtLeast(0)
        var need = 100L
        while (remaining >= need && level < 100) {
            remaining -= need
            level++
            need = 100L + (level - 1) * 50L
        }
        return LevelInfo(level, remaining, need)
    }

    data class Def(
        val id: String,
        val title: String,
        val description: String,
        val emoji: String,
        val check: (LifetimeStats) -> Boolean,
    )

    val defs: List<Def> = listOf(
        Def("first_lock", "First Lock", "Complete your first focus session", "🔒") { it.completedSessions >= 1 },
        Def("focus_today", "Daily Bread", "Focus for 15+ minutes today", "🥖") { it.focusTodayMinutes >= 15 },
        Def("hour_1", "Deep Dive", "Focus for 60 minutes total", "⏳") { it.totalMinutes >= 60 },
        Def("hour_10", "Time Architect", "Focus for 10 hours total", "🏆") { it.totalMinutes >= 600 },
        Def("streak_3", "Warming Up", "Reach a 3-day focus streak", "🔥") { it.streak >= 3 },
        Def("streak_7", "Unbreakable Week", "Reach a 7-day focus streak", "⚡") { it.streak >= 7 },
        Def("streak_30", "Iron Will", "Reach a 30-day focus streak", "🌋") { it.streak >= 30 },
        Def("deny_10", "Gatekeeper", "Resist 10 blocked app attempts", "🛡️") { it.totalAttempts >= 10 },
        Def("deny_50", "Fortress", "Resist 50 blocked app attempts", "🏰") { it.totalAttempts >= 50 },
        Def("deep_60", "Marathon Mind", "Complete a single 60+ minute session", "🧠") { it.longestSessionMinutes >= 60 },
        Def("zen", "Zen Mode", "Finish a 25+ min session with zero distractions", "🧘") { it.zeroDistractionSessions >= 1 },
        Def("night_owl", "Night Owl", "Complete a session after 10 PM", "🌙") { it.nightSessions >= 1 },
        Def("cycle_4", "Pomodoro Pro", "Complete a full pomodoro session", "🍅") { it.fullPomodoros >= 1 },
        Def("level_5", "Rising Star", "Reach level 5", "📈") { levelInfo(it.totalXp).level >= 5 },
    )

    fun newlyUnlocked(stats: LifetimeStats, alreadyUnlocked: Set<String>): List<Def> =
        defs.filter { it.id !in alreadyUnlocked && it.check(stats) }
}

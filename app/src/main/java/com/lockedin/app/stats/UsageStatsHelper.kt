package com.lockedin.app.stats

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import com.lockedin.app.util.AppNames
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayUsage(val day: LocalDate, val totalMs: Long)
data class AppUsage(val packageName: String, val appName: String, val ms: Long)

object UsageStatsHelper {

    fun hasPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun manager(context: Context): UsageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    /** Total screen time per day for the last [days] days, oldest first. */
    fun dailyTotals(context: Context, days: Int): List<DayUsage> {
        if (!hasPermission(context)) return emptyList()
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val start = LocalDate.now().minusDays((days - 1).toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()
        val stats = manager(context).queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now)
        // buckets can overlap; keep the largest value per (day, package)
        val best = HashMap<Pair<LocalDate, String>, Long>()
        for (s in stats) {
            if (s.totalTimeInForeground <= 0) continue
            val day = Instant.ofEpochMilli(s.firstTimeStamp).atZone(zone).toLocalDate()
            val key = day to s.packageName
            if ((best[key] ?: 0L) < s.totalTimeInForeground) best[key] = s.totalTimeInForeground
        }
        val totals = HashMap<LocalDate, Long>()
        for ((key, v) in best) totals[key.first] = (totals[key.first] ?: 0L) + v
        return (0 until days).map { i ->
            val day = LocalDate.now().minusDays((days - 1 - i).toLong())
            DayUsage(day, totals[day] ?: 0L)
        }
    }

    /** Most-used apps since [sinceMs], newest first, limited to [limit]. */
    fun topApps(context: Context, sinceMs: Long, limit: Int): List<AppUsage> {
        if (!hasPermission(context)) return emptyList()
        val now = System.currentTimeMillis()
        val stats = manager(context).queryUsageStats(UsageStatsManager.INTERVAL_BEST, sinceMs, now)
        val byPkg = HashMap<String, Long>()
        for (s in stats) {
            if (s.totalTimeInForeground <= 0) continue
            if (s.lastTimeStamp < sinceMs) continue
            byPkg[s.packageName] = (byPkg[s.packageName] ?: 0L) + s.totalTimeInForeground
        }
        return byPkg.entries
            .map { AppUsage(it.key, AppNames.name(context, it.key), it.value) }
            .sortedByDescending { it.ms }
            .take(limit)
    }
}

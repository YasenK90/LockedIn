package com.lockedin.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appName")
    fun all(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps")
    suspend fun allOnce(): List<BlockedAppEntity>

    @Upsert
    suspend fun upsert(app: BlockedAppEntity)

    @Query("DELETE FROM blocked_apps WHERE packageName = :pkg")
    suspend fun delete(pkg: String)
}

@Dao
interface FocusSessionDao {
    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions")
    suspend fun all(): List<FocusSessionEntity>

    @Query("SELECT COALESCE(SUM(focusMinutes), 0) FROM focus_sessions WHERE startedAt >= :since")
    suspend fun minutesSince(since: Long): Int

    @Query("SELECT COALESCE(SUM(focusMinutes), 0) FROM focus_sessions")
    suspend fun totalMinutes(): Int
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY startMinute")
    fun all(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules")
    suspend fun allOnce(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun byId(id: Long): ScheduleEntity?

    @Upsert
    suspend fun upsert(s: ScheduleEntity): Long

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun delete(id: Long)
}

data class AppCount(val packageName: String, val count: Int)

@Dao
interface BlockedAttemptDao {
    @Insert
    suspend fun insert(a: BlockedAttemptEntity)

    @Query("SELECT COUNT(*) FROM blocked_attempts WHERE at >= :since")
    suspend fun countSince(since: Long): Int

    @Query("SELECT COUNT(*) FROM blocked_attempts")
    suspend fun total(): Int

    @Query(
        "SELECT packageName, COUNT(*) as count FROM blocked_attempts " +
            "WHERE at >= :since GROUP BY packageName ORDER BY count DESC LIMIT :limit"
    )
    suspend fun topSince(since: Long, limit: Int): List<AppCount>
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements")
    fun all(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun allOnce(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(a: AchievementEntity): Long
}

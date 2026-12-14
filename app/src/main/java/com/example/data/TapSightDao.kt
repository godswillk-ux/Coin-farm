package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TapSightDao {
    @Query("SELECT * FROM targets ORDER BY priority ASC, createdAt ASC")
    fun observeAllTargets(): Flow<List<TargetEntity>>

    @Query("SELECT * FROM targets WHERE isEnabled = 1 ORDER BY priority ASC, createdAt ASC")
    suspend fun getEnabledTargetsOnce(): List<TargetEntity>

    @Query("SELECT COUNT(*) FROM targets")
    suspend fun getTargetCount(): Int

    @Query("SELECT * FROM targets WHERE id = :id LIMIT 1")
    suspend fun getTargetById(id: String): TargetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTarget(target: TargetEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTargetsIgnore(targets: List<TargetEntity>)

    @Update
    suspend fun updateTarget(target: TargetEntity)

    @Query("UPDATE targets SET isEnabled = :enabled WHERE id = :id")
    suspend fun setTargetEnabled(id: String, enabled: Boolean)

    @Query("UPDATE targets SET tapCount = tapCount + 1, lastTappedAt = :timestamp WHERE id = :id")
    suspend fun incrementTapCount(id: String, timestamp: Long)

    @Query("DELETE FROM targets WHERE id = :id AND isPreset = 0")
    suspend fun deleteCustomTarget(id: String)

    @Query("SELECT * FROM tap_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentLogs(): Flow<List<TapLogEntity>>

    @Insert
    suspend fun insertLog(log: TapLogEntity)

    @Query("DELETE FROM tap_logs")
    suspend fun clearLogs()

    @Query("SELECT COALESCE(SUM(tapCount), 0) FROM targets")
    fun observeTotalTaps(): Flow<Int>
}

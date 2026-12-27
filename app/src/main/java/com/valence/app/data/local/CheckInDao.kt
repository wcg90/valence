package com.valence.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CheckInDao {

    @Query("SELECT * FROM check_ins ORDER BY epoch_millis DESC")
    fun observeAll(): Flow<List<CheckInEntity>>

    @Query("SELECT * FROM check_ins WHERE epoch_millis BETWEEN :startMillis AND :endMillis ORDER BY epoch_millis DESC")
    fun observeByEpochRange(startMillis: Long, endMillis: Long): Flow<List<CheckInEntity>>

    @Query("SELECT * FROM check_ins WHERE logical_date = :logicalDate ORDER BY epoch_millis DESC")
    fun observeByLogicalDate(logicalDate: String): Flow<List<CheckInEntity>>

    @Query("SELECT * FROM check_ins ORDER BY epoch_millis DESC")
    suspend fun getAllSnapshot(): List<CheckInEntity>

    @Query("SELECT * FROM check_ins WHERE epoch_millis BETWEEN :startMillis AND :endMillis ORDER BY epoch_millis DESC")
    suspend fun getByEpochRange(startMillis: Long, endMillis: Long): List<CheckInEntity>

    @Query("SELECT * FROM check_ins WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CheckInEntity?

    @Query("SELECT * FROM check_ins ORDER BY epoch_millis DESC LIMIT 1")
    suspend fun getLatest(): CheckInEntity?

    @Query("SELECT COUNT(*) FROM check_ins WHERE logical_date = :logicalDate")
    suspend fun countForLogicalDate(logicalDate: String): Int

    @Query(
        """
        SELECT * FROM check_ins
        WHERE epoch_millis >= :sinceEpochMillis
          AND (
              hc_sleep_duration_minutes IS NULL
              OR hc_hrv_rmssd_ms IS NULL
              OR hc_resting_hr_bpm IS NULL
              OR hc_steps_today IS NULL
              OR hc_drinks_today IS NULL
              OR hc_drinks_yesterday IS NULL
          )
        ORDER BY epoch_millis DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentMissingHealthContext(
        sinceEpochMillis: Long,
        limit: Int = 500
    ): List<CheckInEntity>

    @Query(
        """
        SELECT * FROM check_ins
        WHERE epoch_millis >= :sinceEpochMillis
        ORDER BY epoch_millis DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentCheckIns(
        sinceEpochMillis: Long,
        limit: Int = 500
    ): List<CheckInEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CheckInEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CheckInEntity>)

    @Query(
        """
        UPDATE check_ins
        SET hc_sleep_duration_minutes = :sleepMinutes,
            hc_hrv_rmssd_ms = :hrvMs,
            hc_resting_hr_bpm = :restingHrBpm,
            hc_steps_today = :stepsToday,
            hc_drinks_today = :drinksToday,
            hc_drinks_yesterday = :drinksYesterday
        WHERE id = :id
        """
    )
    suspend fun updateHealthContext(
        id: String,
        sleepMinutes: Int?,
        hrvMs: Double?,
        restingHrBpm: Int?,
        stepsToday: Int?,
        drinksToday: Int?,
        drinksYesterday: Int?
    )

    @Query("DELETE FROM check_ins WHERE id = :id")
    suspend fun deleteById(id: String)
}

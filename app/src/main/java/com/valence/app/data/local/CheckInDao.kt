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

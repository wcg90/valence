package com.valence.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiCacheDao {
    @Query("SELECT * FROM ai_cache WHERE cache_key = :cacheKey LIMIT 1")
    fun observeByKey(cacheKey: String): Flow<AiCacheEntity?>

    @Query("SELECT * FROM ai_cache WHERE cache_key = :cacheKey LIMIT 1")
    suspend fun getByKey(cacheKey: String): AiCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AiCacheEntity)

    @Query("DELETE FROM ai_cache WHERE cache_key = :cacheKey")
    suspend fun deleteByKey(cacheKey: String)

    @Query("DELETE FROM ai_cache")
    suspend fun clearAll()
}

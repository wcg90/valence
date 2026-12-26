package com.valence.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomTagDao {

    @Query("SELECT * FROM custom_tags ORDER BY category ASC, id ASC")
    fun observeAll(): Flow<List<CustomTagEntity>>

    @Query("SELECT * FROM custom_tags ORDER BY category ASC, id ASC")
    suspend fun getAllSnapshot(): List<CustomTagEntity>

    @Query("SELECT * FROM custom_tags WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomTagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(tag: CustomTagEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(tags: List<CustomTagEntity>)

    @Query("UPDATE custom_tags SET name = :newName WHERE id = :id")
    suspend fun updateName(id: Long, newName: String)

    @Query("DELETE FROM custom_tags WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM custom_tags")
    suspend fun count(): Int
}

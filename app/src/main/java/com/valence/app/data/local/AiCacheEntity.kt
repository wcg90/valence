package com.valence.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local-only cache for optional Gemini insights (Weekly Emotional Weather Recap and
 * Note & Trigger Themes). Strictly excluded from SAF JSON backups.
 */
@Entity(
    tableName = "ai_cache",
    indices = [
        Index(value = ["kind"])
    ]
)
data class AiCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "cache_key")
    val cacheKey: String,
    @ColumnInfo(name = "kind")
    val kind: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "model")
    val model: String,
    @ColumnInfo(name = "generated_at_epoch_ms")
    val generatedAtEpochMs: Long,
    @ColumnInfo(name = "source_check_in_count")
    val sourceCheckInCount: Int
)

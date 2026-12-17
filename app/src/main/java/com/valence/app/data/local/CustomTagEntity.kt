package com.valence.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.valence.app.domain.model.CustomTag
import com.valence.app.domain.model.TagCategory

@Entity(
    tableName = "custom_tags",
    indices = [
        Index(value = ["category", "name"], unique = true)
    ]
)
data class CustomTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "name") val name: String
)

fun CustomTagEntity.toDomain(): CustomTag = CustomTag(
    id = id,
    category = TagCategory.valueOf(category),
    name = name
)

package com.valence.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [CheckInEntity::class, CustomTagEntity::class],
    version = 1,
    exportSchema = true
)
@TypeConverters(ValenceTypeConverters::class)
abstract class ValenceDatabase : RoomDatabase() {
    abstract fun checkInDao(): CheckInDao
    abstract fun customTagDao(): CustomTagDao

    companion object {
        fun build(context: Context): ValenceDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ValenceDatabase::class.java,
                "valence.db"
            ).build()
    }
}

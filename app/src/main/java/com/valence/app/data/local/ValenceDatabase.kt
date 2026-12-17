package com.valence.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CheckInEntity::class, CustomTagEntity::class],
    version = 2,
    exportSchema = true
)
@TypeConverters(ValenceTypeConverters::class)
abstract class ValenceDatabase : RoomDatabase() {
    abstract fun checkInDao(): CheckInDao
    abstract fun customTagDao(): CustomTagDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE check_ins ADD COLUMN hc_drinks_today INTEGER")
                db.execSQL("ALTER TABLE check_ins ADD COLUMN hc_drinks_yesterday INTEGER")
            }
        }

        fun build(context: Context): ValenceDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ValenceDatabase::class.java,
                "valence.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}

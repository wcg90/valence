package com.valence.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CheckInEntity::class, CustomTagEntity::class, AiCacheEntity::class],
    version = 3,
    exportSchema = true
)
@TypeConverters(ValenceTypeConverters::class)
abstract class ValenceDatabase : RoomDatabase() {
    abstract fun checkInDao(): CheckInDao
    abstract fun customTagDao(): CustomTagDao
    abstract fun aiCacheDao(): AiCacheDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE check_ins ADD COLUMN hc_drinks_today INTEGER")
                db.execSQL("ALTER TABLE check_ins ADD COLUMN hc_drinks_yesterday INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_cache` (
                        `cache_key` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `payload_json` TEXT NOT NULL,
                        `model` TEXT NOT NULL,
                        `generated_at_epoch_ms` INTEGER NOT NULL,
                        `source_check_in_count` INTEGER NOT NULL,
                        PRIMARY KEY(`cache_key`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_cache_kind` ON `ai_cache` (`kind`)")
            }
        }

        fun build(context: Context): ValenceDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                ValenceDatabase::class.java,
                "valence.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

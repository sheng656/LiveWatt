package com.livewatt.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChargingSessionEntity::class,
        ChargingSampleEntity::class,
        BatteryHealthSampleEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class LiveWattDatabase : RoomDatabase() {
    abstract fun chargingDao(): ChargingDao

    companion object {
        // Explicit migration preserves existing v1.0 charging history when upgrading to v1.1
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE charging_sessions ADD COLUMN chargedMah REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    "ALTER TABLE charging_sessions ADD COLUMN estimatedCapacityMah REAL"
                )
                db.execSQL(
                    "ALTER TABLE charging_sessions ADD COLUMN durationMillis INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `battery_health_samples` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL,
                        `estimatedCapacityMah` REAL NOT NULL,
                        `designCapacityMah` REAL,
                        `healthPercent` REAL,
                        `deltaLevelPercent` INTEGER NOT NULL,
                        `source` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: LiveWattDatabase? = null

        fun getInstance(context: Context): LiveWattDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LiveWattDatabase::class.java,
                    "livewatt.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

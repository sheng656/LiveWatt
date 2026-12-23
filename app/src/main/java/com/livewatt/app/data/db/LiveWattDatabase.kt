package com.livewatt.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ChargingSessionEntity::class, ChargingSampleEntity::class],
    version = 1,
    exportSchema = true
)
abstract class LiveWattDatabase : RoomDatabase() {
    abstract fun chargingDao(): ChargingDao

    companion object {
        @Volatile
        private var instance: LiveWattDatabase? = null

        fun getInstance(context: Context): LiveWattDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LiveWattDatabase::class.java,
                    "livewatt.db"
                ).build().also { instance = it }
            }
        }
    }
}

package com.livewatt.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "charging_sessions")
data class ChargingSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val startLevel: Int,
    val endLevel: Int,
    val peakWatts: Double,
    val avgWatts: Double,
    val peakTempC: Double,
    val plugSource: String,
    @ColumnInfo(defaultValue = "0.0")
    val chargedMah: Double = 0.0,
    val estimatedCapacityMah: Double? = null,
    @ColumnInfo(defaultValue = "0")
    val durationMillis: Long = 0L
)

@Entity(
    tableName = "charging_samples",
    foreignKeys = [
        ForeignKey(
            entity = ChargingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class ChargingSampleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sessionId: Long,
    val timestampMillis: Long,
    val watts: Double,
    val currentMa: Double,
    val voltageMv: Int,
    val tempC: Double,
    val levelPercent: Int
)

@Entity(tableName = "battery_health_samples")
data class BatteryHealthSampleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val recordedAtMillis: Long,
    val estimatedCapacityMah: Double,
    val designCapacityMah: Double?,
    val healthPercent: Double?,
    val deltaLevelPercent: Int,
    val source: String
)

package com.livewatt.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChargingDao {
    @Query("SELECT * FROM charging_sessions ORDER BY startedAtMillis DESC")
    fun observeSessions(): Flow<List<ChargingSessionEntity>>

    @Query("SELECT * FROM charging_samples WHERE sessionId = :sessionId ORDER BY timestampMillis ASC")
    fun observeSamplesForSession(sessionId: Long): Flow<List<ChargingSampleEntity>>

    @Query("SELECT * FROM battery_health_samples ORDER BY recordedAtMillis DESC")
    fun observeHealthSamples(): Flow<List<BatteryHealthSampleEntity>>

    @Insert
    suspend fun insertSession(session: ChargingSessionEntity): Long

    @Update
    suspend fun updateSession(session: ChargingSessionEntity)

    @Insert
    suspend fun insertSample(sample: ChargingSampleEntity)

    @Insert
    suspend fun insertSamples(samples: List<ChargingSampleEntity>)

    @Insert
    suspend fun insertHealthSample(sample: BatteryHealthSampleEntity): Long

    @Insert
    suspend fun insertHealthSamples(samples: List<BatteryHealthSampleEntity>)

    @Query("DELETE FROM charging_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM charging_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM battery_health_samples")
    suspend fun deleteAllHealthSamples()

    @Query(
        """
        DELETE FROM charging_sessions
        WHERE id NOT IN (
            SELECT id FROM charging_sessions
            ORDER BY startedAtMillis DESC
            LIMIT :keepCount
        )
        """
    )
    suspend fun pruneOldSessions(keepCount: Int = 100)

    @Query(
        """
        DELETE FROM battery_health_samples
        WHERE id NOT IN (
            SELECT id FROM battery_health_samples
            ORDER BY recordedAtMillis DESC
            LIMIT :keepCount
        )
        """
    )
    suspend fun pruneOldHealthSamples(keepCount: Int = 60)
}

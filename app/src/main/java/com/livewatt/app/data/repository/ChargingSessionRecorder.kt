package com.livewatt.app.data.repository

import com.livewatt.app.data.db.ChargingDao
import com.livewatt.app.data.db.ChargingSampleEntity
import com.livewatt.app.data.db.ChargingSessionEntity
import com.livewatt.app.domain.model.BatteryTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Pure session aggregation logic kept separate from Room so lifecycle and filtering rules
 * can be unit tested directly without an Android database.
 */
class ChargingSessionTracker(
    val sampleIntervalMs: Long = SAMPLE_INTERVAL_MS,
    val minDurationMs: Long = MIN_SESSION_DURATION_MS
) {
    data class ActiveState(
        val startedAtMillis: Long,
        val lastSampleAtMillis: Long,
        val startLevel: Int,
        val endLevel: Int,
        val peakWatts: Double,
        val wattsSum: Double,
        val sampleCount: Int,
        val peakTempC: Double,
        val plugSource: String
    ) {
        val averageWatts: Double
            get() = if (sampleCount > 0) wattsSum / sampleCount else 0.0
    }

    sealed class Action {
        data object None : Action()
        data class StartSession(val state: ActiveState, val sampleWatts: Double) : Action()
        data class RecordSample(val state: ActiveState, val sampleWatts: Double) : Action()
        data class FinalizeSession(val state: ActiveState, val keepSession: Boolean) : Action()
    }

    var activeState: ActiveState? = null
        private set

    fun onTelemetry(telemetry: BatteryTelemetry): Action {
        val current = activeState
        if (telemetry.isCharging) {
            if (current == null) {
                val created = ActiveState(
                    startedAtMillis = telemetry.timestampMillis,
                    lastSampleAtMillis = telemetry.timestampMillis,
                    startLevel = telemetry.levelPercent,
                    endLevel = telemetry.levelPercent,
                    peakWatts = telemetry.watts.coerceAtLeast(0.0),
                    wattsSum = telemetry.watts.coerceAtLeast(0.0),
                    sampleCount = 1,
                    peakTempC = telemetry.temperatureC,
                    plugSource = telemetry.plugSource.name
                )
                activeState = created
                return Action.StartSession(created, telemetry.watts.coerceAtLeast(0.0))
            }

            val updatedPeakW = maxOf(current.peakWatts, telemetry.watts.coerceAtLeast(0.0), telemetry.instantWatts.coerceAtLeast(0.0))
            val updatedPeakT = maxOf(current.peakTempC, telemetry.temperatureC)
            val elapsedSinceSample = telemetry.timestampMillis - current.lastSampleAtMillis

            return if (elapsedSinceSample >= sampleIntervalMs) {
                val updated = current.copy(
                    lastSampleAtMillis = telemetry.timestampMillis,
                    endLevel = telemetry.levelPercent,
                    peakWatts = updatedPeakW,
                    wattsSum = current.wattsSum + telemetry.watts.coerceAtLeast(0.0),
                    sampleCount = current.sampleCount + 1,
                    peakTempC = updatedPeakT
                )
                activeState = updated
                Action.RecordSample(updated, telemetry.watts.coerceAtLeast(0.0))
            } else {
                activeState = current.copy(
                    endLevel = telemetry.levelPercent,
                    peakWatts = updatedPeakW,
                    peakTempC = updatedPeakT
                )
                Action.None
            }
        } else if (current != null) {
            val durationMs = (telemetry.timestampMillis - current.startedAtMillis).coerceAtLeast(0L)
            val gainedPercent = current.endLevel - current.startLevel
            // Discard accidental cable bumps so history stays meaningful
            val keep = durationMs >= minDurationMs || gainedPercent > 0
            activeState = null
            return Action.FinalizeSession(current, keepSession = keep)
        }
        return Action.None
    }

    fun forceFinalize(nowMillis: Long): Action.FinalizeSession? {
        val current = activeState ?: return null
        val durationMs = (nowMillis - current.startedAtMillis).coerceAtLeast(0L)
        val keep = durationMs >= minDurationMs || (current.endLevel - current.startLevel) > 0
        activeState = null
        return Action.FinalizeSession(current, keepSession = keep)
    }

    companion object {
        const val SAMPLE_INTERVAL_MS = 5_000L
        const val MIN_SESSION_DURATION_MS = 30_000L
    }
}

class ChargingSessionRecorder(
    private val dao: ChargingDao
) {
    private val tracker = ChargingSessionTracker()
    private val mutex = Mutex()
    private var activeSessionId: Long? = null

    private val _sparklineWatts = MutableStateFlow<List<Float>>(emptyList())
    val sparklineWatts: StateFlow<List<Float>> = _sparklineWatts.asStateFlow()

    suspend fun onTelemetry(telemetry: BatteryTelemetry) {
        updateSparkline(telemetry)

        mutex.withLock {
            when (val action = tracker.onTelemetry(telemetry)) {
                is ChargingSessionTracker.Action.None -> Unit
                is ChargingSessionTracker.Action.StartSession -> {
                    val s = action.state
                    val id = dao.insertSession(
                        ChargingSessionEntity(
                            startedAtMillis = s.startedAtMillis,
                            endedAtMillis = s.startedAtMillis,
                            startLevel = s.startLevel,
                            endLevel = s.endLevel,
                            peakWatts = s.peakWatts,
                            avgWatts = s.averageWatts,
                            peakTempC = s.peakTempC,
                            plugSource = s.plugSource
                        )
                    )
                    activeSessionId = id
                    dao.insertSample(
                        ChargingSampleEntity(
                            sessionId = id,
                            timestampMillis = telemetry.timestampMillis,
                            watts = action.sampleWatts,
                            currentMa = telemetry.currentMa,
                            voltageMv = (telemetry.voltageV * 1000).toInt(),
                            tempC = telemetry.temperatureC,
                            levelPercent = telemetry.levelPercent
                        )
                    )
                    dao.pruneOldSessions(MAX_STORED_SESSIONS)
                }

                is ChargingSessionTracker.Action.RecordSample -> {
                    val id = activeSessionId ?: return
                    val s = action.state
                    dao.insertSample(
                        ChargingSampleEntity(
                            sessionId = id,
                            timestampMillis = telemetry.timestampMillis,
                            watts = action.sampleWatts,
                            currentMa = telemetry.currentMa,
                            voltageMv = (telemetry.voltageV * 1000).toInt(),
                            tempC = telemetry.temperatureC,
                            levelPercent = telemetry.levelPercent
                        )
                    )
                    dao.updateSession(
                        ChargingSessionEntity(
                            id = id,
                            startedAtMillis = s.startedAtMillis,
                            endedAtMillis = telemetry.timestampMillis,
                            startLevel = s.startLevel,
                            endLevel = s.endLevel,
                            peakWatts = s.peakWatts,
                            avgWatts = s.averageWatts,
                            peakTempC = s.peakTempC,
                            plugSource = s.plugSource
                        )
                    )
                }

                is ChargingSessionTracker.Action.FinalizeSession -> {
                    val id = activeSessionId ?: return
                    if (action.keepSession) {
                        val s = action.state
                        dao.updateSession(
                            ChargingSessionEntity(
                                id = id,
                                startedAtMillis = s.startedAtMillis,
                                endedAtMillis = telemetry.timestampMillis,
                                startLevel = s.startLevel,
                                endLevel = s.endLevel,
                                peakWatts = s.peakWatts,
                                avgWatts = s.averageWatts,
                                peakTempC = s.peakTempC,
                                plugSource = s.plugSource
                            )
                        )
                    } else {
                        dao.deleteSession(id)
                    }
                    activeSessionId = null
                }
            }
        }
    }

    suspend fun finalizeActiveSession(nowMillis: Long = System.currentTimeMillis()) {
        mutex.withLock {
            val id = activeSessionId ?: return
            val action = tracker.forceFinalize(nowMillis) ?: return
            if (action.keepSession) {
                val s = action.state
                dao.updateSession(
                    ChargingSessionEntity(
                        id = id,
                        startedAtMillis = s.startedAtMillis,
                        endedAtMillis = nowMillis,
                        startLevel = s.startLevel,
                        endLevel = s.endLevel,
                        peakWatts = s.peakWatts,
                        avgWatts = s.averageWatts,
                        peakTempC = s.peakTempC,
                        plugSource = s.plugSource
                    )
                )
            } else {
                dao.deleteSession(id)
            }
            activeSessionId = null
        }
    }

    private fun updateSparkline(telemetry: BatteryTelemetry) {
        val value = if (telemetry.isCharging) telemetry.watts.coerceAtLeast(0.0).toFloat() else 0f
        val current = _sparklineWatts.value
        val next = if (current.size >= MAX_SPARKLINE_POINTS) {
            current.drop(1) + value
        } else {
            current + value
        }
        _sparklineWatts.value = next
    }

    companion object {
        private const val MAX_SPARKLINE_POINTS = 60
        private const val MAX_STORED_SESSIONS = 100
    }
}

package com.livewatt.app.data.repository

import com.livewatt.app.data.db.BatteryHealthSampleEntity
import com.livewatt.app.data.db.ChargingDao
import com.livewatt.app.data.db.ChargingSampleEntity
import com.livewatt.app.data.db.ChargingSessionEntity
import com.livewatt.app.domain.BatteryHealthEstimator
import com.livewatt.app.domain.model.ActiveSessionStats
import com.livewatt.app.domain.model.BatteryTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Pure session aggregation logic kept separate from Room so lifecycle, mAh integration,
 * and health-sample filtering rules can be unit tested directly.
 */
class ChargingSessionTracker(
    val sampleIntervalMs: Long = SAMPLE_INTERVAL_MS,
    val minDurationMs: Long = MIN_SESSION_DURATION_MS
) {
    data class ActiveState(
        val startedAtMillis: Long,
        val lastTimestampMillis: Long,
        val lastSampleAtMillis: Long,
        val startLevel: Int,
        val endLevel: Int,
        val peakWatts: Double,
        val wattsSum: Double,
        val sampleCount: Int,
        val peakTempC: Double,
        val plugSource: String,
        val chargedMah: Double = 0.0,
        val startChargeCounterUah: Long? = null,
        val endChargeCounterUah: Long? = null
    ) {
        val averageWatts: Double
            get() = if (sampleCount > 0) wattsSum / sampleCount else 0.0

        val durationMillis: Long
            get() = (lastTimestampMillis - startedAtMillis).coerceAtLeast(0L)

        val deltaLevelPercent: Int
            get() = (endLevel - startLevel).coerceAtLeast(0)
    }

    sealed class Action {
        data object None : Action()
        data class StartSession(val state: ActiveState, val sampleWatts: Double) : Action()
        data class RecordSample(val state: ActiveState, val sampleWatts: Double) : Action()
        data class FinalizeSession(
            val state: ActiveState,
            val keepSession: Boolean,
            val healthEstimate: BatteryHealthEstimator.SessionEstimate?
        ) : Action()
    }

    var activeState: ActiveState? = null
        private set

    fun onTelemetry(telemetry: BatteryTelemetry): Action {
        val current = activeState
        if (telemetry.isCharging) {
            if (current == null) {
                val created = ActiveState(
                    startedAtMillis = telemetry.timestampMillis,
                    lastTimestampMillis = telemetry.timestampMillis,
                    lastSampleAtMillis = telemetry.timestampMillis,
                    startLevel = telemetry.levelPercent,
                    endLevel = telemetry.levelPercent,
                    peakWatts = telemetry.watts.coerceAtLeast(0.0),
                    wattsSum = telemetry.watts.coerceAtLeast(0.0),
                    sampleCount = 1,
                    peakTempC = telemetry.temperatureC,
                    plugSource = telemetry.plugSource.name,
                    chargedMah = 0.0,
                    startChargeCounterUah = telemetry.chargeCounterUah,
                    endChargeCounterUah = telemetry.chargeCounterUah
                )
                activeState = created
                return Action.StartSession(created, telemetry.watts.coerceAtLeast(0.0))
            }

            // Integrate positive charging current over elapsed time; cap single tick delta to avoid clock jumps
            val dtMs = (telemetry.timestampMillis - current.lastTimestampMillis).coerceIn(0L, MAX_INTEGRATION_STEP_MS)
            val deltaMah = if (telemetry.currentMa > 0.0) {
                telemetry.currentMa * (dtMs / 3_600_000.0)
            } else {
                0.0
            }

            val updatedPeakW = maxOf(
                current.peakWatts,
                telemetry.watts.coerceAtLeast(0.0),
                telemetry.instantWatts.coerceAtLeast(0.0)
            )
            val updatedPeakT = maxOf(current.peakTempC, telemetry.temperatureC)
            val updatedStartCounter = current.startChargeCounterUah ?: telemetry.chargeCounterUah
            val updatedEndCounter = telemetry.chargeCounterUah ?: current.endChargeCounterUah
            val elapsedSinceSample = telemetry.timestampMillis - current.lastSampleAtMillis

            return if (elapsedSinceSample >= sampleIntervalMs) {
                val updated = current.copy(
                    lastTimestampMillis = telemetry.timestampMillis,
                    lastSampleAtMillis = telemetry.timestampMillis,
                    endLevel = telemetry.levelPercent,
                    peakWatts = updatedPeakW,
                    wattsSum = current.wattsSum + telemetry.watts.coerceAtLeast(0.0),
                    sampleCount = current.sampleCount + 1,
                    peakTempC = updatedPeakT,
                    chargedMah = current.chargedMah + deltaMah,
                    startChargeCounterUah = updatedStartCounter,
                    endChargeCounterUah = updatedEndCounter
                )
                activeState = updated
                Action.RecordSample(updated, telemetry.watts.coerceAtLeast(0.0))
            } else {
                activeState = current.copy(
                    lastTimestampMillis = telemetry.timestampMillis,
                    endLevel = telemetry.levelPercent,
                    peakWatts = updatedPeakW,
                    peakTempC = updatedPeakT,
                    chargedMah = current.chargedMah + deltaMah,
                    startChargeCounterUah = updatedStartCounter,
                    endChargeCounterUah = updatedEndCounter
                )
                Action.None
            }
        } else if (current != null) {
            val finalizedState = current.copy(lastTimestampMillis = maxOf(current.lastTimestampMillis, telemetry.timestampMillis))
            val durationMs = finalizedState.durationMillis
            val gainedPercent = finalizedState.endLevel - finalizedState.startLevel
            // Discard accidental cable bumps so history stays meaningful
            val keep = durationMs >= minDurationMs || gainedPercent > 0
            val healthEstimate = if (keep) {
                BatteryHealthEstimator.estimateFromSession(
                    deltaLevelPercent = finalizedState.deltaLevelPercent,
                    startChargeCounterUah = finalizedState.startChargeCounterUah,
                    endChargeCounterUah = finalizedState.endChargeCounterUah,
                    integratedChargedMah = finalizedState.chargedMah
                )
            } else {
                null
            }
            activeState = null
            return Action.FinalizeSession(finalizedState, keepSession = keep, healthEstimate = healthEstimate)
        }
        return Action.None
    }

    fun forceFinalize(nowMillis: Long): Action.FinalizeSession? {
        val current = activeState ?: return null
        val finalizedState = current.copy(lastTimestampMillis = maxOf(current.lastTimestampMillis, nowMillis))
        val keep = finalizedState.durationMillis >= minDurationMs || finalizedState.deltaLevelPercent > 0
        val healthEstimate = if (keep) {
            BatteryHealthEstimator.estimateFromSession(
                deltaLevelPercent = finalizedState.deltaLevelPercent,
                startChargeCounterUah = finalizedState.startChargeCounterUah,
                endChargeCounterUah = finalizedState.endChargeCounterUah,
                integratedChargedMah = finalizedState.chargedMah
            )
        } else {
            null
        }
        activeState = null
        return Action.FinalizeSession(finalizedState, keepSession = keep, healthEstimate = healthEstimate)
    }

    companion object {
        const val SAMPLE_INTERVAL_MS = 5_000L
        const val MIN_SESSION_DURATION_MS = 30_000L
        const val MAX_INTEGRATION_STEP_MS = 30_000L
    }
}

class ChargingSessionRecorder(
    private val dao: ChargingDao,
    private val designCapacityProvider: () -> Double? = { null }
) {
    private val tracker = ChargingSessionTracker()
    private val mutex = Mutex()
    private var activeSessionId: Long? = null

    private val _sparklineWatts = MutableStateFlow<List<Float>>(emptyList())
    val sparklineWatts: StateFlow<List<Float>> = _sparklineWatts.asStateFlow()

    private val _activeSessionStats = MutableStateFlow(ActiveSessionStats())
    val activeSessionStats: StateFlow<ActiveSessionStats> = _activeSessionStats.asStateFlow()

    suspend fun onTelemetry(telemetry: BatteryTelemetry) {
        updateSparkline(telemetry)

        mutex.withLock {
            val action = tracker.onTelemetry(telemetry)
            publishActiveStats(tracker.activeState)

            when (action) {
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
                            plugSource = s.plugSource,
                            chargedMah = s.chargedMah,
                            estimatedCapacityMah = null,
                            durationMillis = 0L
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
                            plugSource = s.plugSource,
                            chargedMah = s.chargedMah,
                            estimatedCapacityMah = null,
                            durationMillis = s.durationMillis
                        )
                    )
                }

                is ChargingSessionTracker.Action.FinalizeSession -> {
                    handleFinalize(action, telemetry.timestampMillis)
                }
            }
        }
    }

    suspend fun finalizeActiveSession(nowMillis: Long = System.currentTimeMillis()) {
        mutex.withLock {
            val action = tracker.forceFinalize(nowMillis) ?: return
            publishActiveStats(null)
            handleFinalize(action, nowMillis)
        }
    }

    private suspend fun handleFinalize(
        action: ChargingSessionTracker.Action.FinalizeSession,
        endedAtMillis: Long
    ) {
        val id = activeSessionId ?: return
        if (action.keepSession) {
            val s = action.state
            val estimate = action.healthEstimate
            dao.updateSession(
                ChargingSessionEntity(
                    id = id,
                    startedAtMillis = s.startedAtMillis,
                    endedAtMillis = endedAtMillis,
                    startLevel = s.startLevel,
                    endLevel = s.endLevel,
                    peakWatts = s.peakWatts,
                    avgWatts = s.averageWatts,
                    peakTempC = s.peakTempC,
                    plugSource = s.plugSource,
                    chargedMah = s.chargedMah,
                    estimatedCapacityMah = estimate?.estimatedCapacityMah,
                    durationMillis = s.durationMillis
                )
            )
            if (estimate != null) {
                val designMah = designCapacityProvider()
                val healthPct = if (designMah != null && designMah > 0.0) {
                    ((estimate.estimatedCapacityMah / designMah) * 100.0).coerceIn(1.0, 110.0)
                } else {
                    null
                }
                dao.insertHealthSample(
                    BatteryHealthSampleEntity(
                        recordedAtMillis = endedAtMillis,
                        estimatedCapacityMah = estimate.estimatedCapacityMah,
                        designCapacityMah = designMah,
                        healthPercent = healthPct,
                        deltaLevelPercent = s.deltaLevelPercent,
                        source = estimate.source
                    )
                )
                dao.pruneOldHealthSamples(MAX_STORED_HEALTH_SAMPLES)
            }
        } else {
            dao.deleteSession(id)
        }
        activeSessionId = null
    }

    private fun publishActiveStats(state: ChargingSessionTracker.ActiveState?) {
        _activeSessionStats.value = if (state == null) {
            ActiveSessionStats()
        } else {
            ActiveSessionStats(
                isActive = true,
                chargedMah = state.chargedMah,
                durationMillis = state.durationMillis,
                avgWatts = state.averageWatts,
                peakWatts = state.peakWatts,
                peakTempC = state.peakTempC,
                startLevel = state.startLevel,
                currentLevel = state.endLevel
            )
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
        private const val MAX_STORED_HEALTH_SAMPLES = 60
    }
}

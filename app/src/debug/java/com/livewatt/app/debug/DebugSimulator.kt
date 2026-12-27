package com.livewatt.app.debug

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.livewatt.app.AppContainer
import com.livewatt.app.data.db.BatteryHealthSampleEntity
import com.livewatt.app.data.db.ChargingSampleEntity
import com.livewatt.app.data.db.ChargingSessionEntity
import com.livewatt.app.domain.model.BatteryHealthStatus
import com.livewatt.app.domain.model.PlugSource
import com.livewatt.app.domain.model.RawBatterySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.sin

/**
 * Debug-only simulator compiled exclusively into debug builds. Release source set ships a no-op stub.
 */
object DebugSimulator {
    const val isAvailable: Boolean = true

    private val _overrideSnapshot = MutableStateFlow<RawBatterySnapshot?>(null)
    val overrideSnapshot: StateFlow<RawBatterySnapshot?> = _overrideSnapshot.asStateFlow()

    private val _proOverride = MutableStateFlow<Boolean?>(null)
    val proOverride: StateFlow<Boolean?> = _proOverride.asStateFlow()

    private val _designCapacityOverrideMah = MutableStateFlow<Int?>(null)
    val designCapacityOverrideMah: StateFlow<Int?> = _designCapacityOverrideMah.asStateFlow()

    fun setProOverride(enabled: Boolean?) {
        _proOverride.value = enabled
    }

    fun simulateCharging(
        wattsTarget: Double,
        levelPercent: Int = 62,
        tempTenthsC: Int = 348,
        cycleCount: Int? = 342
    ) {
        val voltageMv = 4150
        val currentUa = ((wattsTarget / 4.15) * 1_000_000.0).toLong()
        val designMah = _designCapacityOverrideMah.value ?: 5000
        _overrideSnapshot.value = RawBatterySnapshot(
            timestampMillis = System.currentTimeMillis(),
            currentNowRaw = currentUa,
            currentAverageRaw = currentUa,
            voltageMv = voltageMv,
            temperatureTenthsC = tempTenthsC,
            levelPercent = levelPercent,
            isCharging = true,
            isFull = levelPercent >= 100,
            plugSource = PlugSource.AC,
            health = if (tempTenthsC >= 420) BatteryHealthStatus.OVERHEAT else BatteryHealthStatus.GOOD,
            cycleCount = cycleCount,
            chargeCounterUah = (designMah * (levelPercent / 100.0) * 1000.0).toLong(),
            systemChargeTimeRemainingMs = if (levelPercent < 100) ((100 - levelPercent) * 65_000L) else null
        )
    }

    fun simulateHealthProfile(designMah: Int = 5000, cycleCount: Int = 342) {
        _designCapacityOverrideMah.value = designMah
        val existing = _overrideSnapshot.value
        if (existing != null) {
            _overrideSnapshot.value = existing.copy(cycleCount = cycleCount)
        } else {
            simulateCharging(wattsTarget = 45.0, levelPercent = 64, tempTenthsC = 352, cycleCount = cycleCount)
        }
    }

    fun clearSimulation() {
        _overrideSnapshot.value = null
        _designCapacityOverrideMah.value = null
    }

    suspend fun seedSampleSessions(container: AppContainer) {
        val now = System.currentTimeMillis()
        val configs = listOf(
            Triple(now - 3 * 3600_000L, 45.0, 22 to 85),
            Triple(now - 26 * 3600_000L, 28.5, 34 to 92),
            Triple(now - 52 * 3600_000L, 88.0, 15 to 80)
        )

        configs.forEach { (start, peakW, range) ->
            val durationMs = 42 * 60_000L
            val points = 32
            val sessionId = container.chargingDao.insertSession(
                ChargingSessionEntity(
                    startedAtMillis = start,
                    endedAtMillis = start + durationMs,
                    startLevel = range.first,
                    endLevel = range.second,
                    peakWatts = peakW,
                    avgWatts = peakW * 0.64,
                    peakTempC = 39.2,
                    plugSource = "AC",
                    chargedMah = ((range.second - range.first) * 46.0),
                    estimatedCapacityMah = 4680.0,
                    durationMillis = durationMs
                )
            )
            val samples = (0 until points).map { idx ->
                val frac = idx.toDouble() / (points - 1)
                val taper = when {
                    frac < 0.1 -> 0.55 + frac * 4.5
                    frac < 0.55 -> 1.0 - (frac - 0.1) * 0.25
                    else -> 0.88 * (1.0 - (frac - 0.55) * 1.45).coerceAtLeast(0.18)
                }
                val watts = peakW * taper + sin(idx * 0.9) * 1.2
                val temp = 29.0 + frac * 9.5 - (if (frac > 0.7) (frac - 0.7) * 8.0 else 0.0)
                val level = range.first + ((range.second - range.first) * frac).toInt()
                ChargingSampleEntity(
                    sessionId = sessionId,
                    timestampMillis = start + (durationMs * frac).toLong(),
                    watts = watts.coerceAtLeast(3.5),
                    currentMa = (watts / 4.2) * 1000.0,
                    voltageMv = 4200,
                    tempC = temp,
                    levelPercent = level
                )
            }
            container.chargingDao.insertSamples(samples)
        }
    }

    suspend fun seedHealthSamples(container: AppContainer) {
        _designCapacityOverrideMah.value = 5000
        val now = System.currentTimeMillis()
        val points = listOf(4820.0, 4790.0, 4755.0, 4720.0, 4695.0, 4675.0)
        val entities = points.mapIndexed { idx, cap ->
            val daysAgo = (points.size - 1 - idx) * 20L
            BatteryHealthSampleEntity(
                recordedAtMillis = now - daysAgo * 86_400_000L,
                estimatedCapacityMah = cap,
                designCapacityMah = 5000.0,
                healthPercent = (cap / 5000.0) * 100.0,
                deltaLevelPercent = 42 + idx * 3,
                source = "CHARGE_COUNTER"
            )
        }
        container.chargingDao.insertHealthSamples(entities)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebugSimulatorSection(container: AppContainer) {
    val scope = rememberCoroutineScope()
    val proOverride by DebugSimulator.proOverride.collectAsState()
    val isProActive = proOverride == true
    val activeSim by DebugSimulator.overrideSnapshot.collectAsState()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF140D05),
        border = BorderStroke(1.dp, Color(0xFFFFB020).copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "DEV SIMULATOR (DEBUG BUILD ONLY)",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFFB020),
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Simulate Pro Unlocked",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                Switch(
                    checked = isProActive,
                    onCheckedChange = { DebugSimulator.setProOverride(if (it) true else null) }
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SimChip("18W") { DebugSimulator.simulateCharging(18.0, levelPercent = 54, tempTenthsC = 325) }
                SimChip("45W") { DebugSimulator.simulateCharging(45.0, levelPercent = 64, tempTenthsC = 358) }
                SimChip("90W") { DebugSimulator.simulateCharging(90.0, levelPercent = 41, tempTenthsC = 382) }
                SimChip("43°C Hot") { DebugSimulator.simulateCharging(36.0, levelPercent = 72, tempTenthsC = 432) }
                SimChip("81% Limit") { DebugSimulator.simulateCharging(22.0, levelPercent = 81, tempTenthsC = 345) }
                SimChip("Health 342 cyc") { DebugSimulator.simulateHealthProfile(designMah = 5000, cycleCount = 342) }
                SimChip("Seed Health") {
                    scope.launch { DebugSimulator.seedHealthSamples(container) }
                }
                SimChip("Seed History") {
                    scope.launch { DebugSimulator.seedSampleSessions(container) }
                }
                if (activeSim != null) {
                    SimChip("Real Battery") { DebugSimulator.clearSimulation() }
                }
            }
        }
    }
}

@Composable
private fun SimChip(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Color(0xFFFFB020).copy(alpha = 0.45f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFD07A))
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

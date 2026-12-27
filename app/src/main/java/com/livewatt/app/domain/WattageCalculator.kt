package com.livewatt.app.domain

import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.CalibrationSettings
import com.livewatt.app.domain.model.ChargeTier
import com.livewatt.app.domain.model.PolarityMode
import com.livewatt.app.domain.model.RawBatterySnapshot
import com.livewatt.app.domain.model.UnitMode
import kotlin.math.abs

/**
 * Pure Kotlin power telemetry engine isolating Android OEM BatteryManager quirks
 * (µA vs mA scaling, inverted sign polarity, and dual-cell 2x series packs).
 */
class WattageCalculator(
    private val emaAlpha: Double = DEFAULT_EMA_ALPHA
) {
    private var smoothedWatts: Double? = null
    private var smoothedCurrentMa: Double? = null
    private var peakSessionWatts: Double = 0.0
    private var lastChargingState: Boolean = false

    fun calculate(
        raw: RawBatterySnapshot,
        calibration: CalibrationSettings
    ): BatteryTelemetry {
        // Reset filter and session peak whenever charging transitions to avoid stale spikes
        if (raw.isCharging != lastChargingState) {
            smoothedWatts = null
            smoothedCurrentMa = null
            peakSessionWatts = 0.0
            lastChargingState = raw.isCharging
        }

        val unitIsMicroamps = resolveIsMicroamps(raw.currentNowRaw, calibration.unitMode)
        val rawMa = if (unitIsMicroamps) {
            raw.currentNowRaw / 1000.0
        } else {
            raw.currentNowRaw.toDouble()
        }

        val invertPolarity = resolveShouldInvert(rawMa, raw.isCharging, calibration.polarityMode)
        val signedMa = if (invertPolarity) -rawMa else rawMa

        // Dual-cell series packs (common on OnePlus/OPPO/Xiaomi) report current for half the pack voltage
        val cellMultiplier = if (calibration.dualCellMultiplier) 2.0 else 1.0
        val voltageV = raw.voltageMv.coerceAtLeast(0) / 1000.0

        val displayedCurrentMa = if (raw.isCharging) {
            abs(signedMa) * cellMultiplier
        } else {
            signedMa * cellMultiplier
        }

        val instantWatts = if (voltageV > 0.0) {
            val baseWatts = voltageV * (abs(signedMa) / 1000.0) * cellMultiplier
            if (raw.isCharging) baseWatts else -baseWatts
        } else {
            0.0
        }

        val effectiveWatts: Double
        val effectiveCurrentMa: Double
        if (calibration.smoothingEnabled) {
            val prevW = smoothedWatts
            val prevI = smoothedCurrentMa
            effectiveWatts = if (prevW == null) instantWatts else prevW + emaAlpha * (instantWatts - prevW)
            effectiveCurrentMa = if (prevI == null) displayedCurrentMa else prevI + emaAlpha * (displayedCurrentMa - prevI)
            smoothedWatts = effectiveWatts
            smoothedCurrentMa = effectiveCurrentMa
        } else {
            effectiveWatts = instantWatts
            effectiveCurrentMa = displayedCurrentMa
            smoothedWatts = instantWatts
            smoothedCurrentMa = displayedCurrentMa
        }

        val sanitizedInstantWatts = if (raw.isCharging) instantWatts.coerceAtLeast(0.0) else instantWatts
        val sanitizedDisplayWatts = if (raw.isCharging) effectiveWatts.coerceAtLeast(0.0) else effectiveWatts

        if (raw.isCharging) {
            val candidatePeak = maxOf(sanitizedInstantWatts, sanitizedDisplayWatts)
            if (candidatePeak > peakSessionWatts) {
                peakSessionWatts = candidatePeak
            }
        }

        val chargeTier = classifyTier(
            watts = if (raw.isCharging) sanitizedDisplayWatts else 0.0,
            isCharging = raw.isCharging
        )

        return BatteryTelemetry(
            timestampMillis = raw.timestampMillis,
            watts = sanitizedDisplayWatts,
            instantWatts = sanitizedInstantWatts,
            peakSessionWatts = peakSessionWatts,
            currentMa = effectiveCurrentMa,
            voltageV = voltageV,
            temperatureC = raw.temperatureTenthsC / 10.0,
            levelPercent = raw.levelPercent.coerceIn(0, 100),
            isCharging = raw.isCharging,
            isFull = raw.isFull,
            plugSource = raw.plugSource,
            chargeTier = chargeTier,
            health = raw.health,
            detectedUnitWasMicroamps = unitIsMicroamps,
            polarityWasInverted = invertPolarity,
            cycleCount = raw.cycleCount,
            chargeCounterUah = raw.chargeCounterUah,
            energyCounterNwh = raw.energyCounterNwh,
            systemChargeTimeRemainingMs = raw.systemChargeTimeRemainingMs,
            chargingStatusCode = raw.chargingStatusCode,
            capacityLevelCode = raw.capacityLevelCode
        )
    }

    fun reset() {
        smoothedWatts = null
        smoothedCurrentMa = null
        peakSessionWatts = 0.0
        lastChargingState = false
    }

    private fun resolveIsMicroamps(rawValue: Long, mode: UnitMode): Boolean = when (mode) {
        UnitMode.MICROAMPS -> true
        UnitMode.MILLIAMPS -> false
        // Most modern Android devices report µA (hundreds of thousands to millions);
        // values within 1..15,000 almost always indicate an OEM reporting mA directly.
        UnitMode.AUTO -> abs(rawValue) !in 1L..MA_HEURISTIC_MAX
    }

    private fun resolveShouldInvert(
        rawMa: Double,
        isCharging: Boolean,
        mode: PolarityMode
    ): Boolean = when (mode) {
        PolarityMode.NORMAL -> false
        PolarityMode.INVERTED -> true
        PolarityMode.AUTO -> {
            if (isCharging && rawMa < 0.0) true
            else !isCharging && rawMa > 0.0
        }
    }

    companion object {
        const val DEFAULT_EMA_ALPHA = 0.35
        private const val MA_HEURISTIC_MAX = 15_000L

        fun classifyTier(watts: Double, isCharging: Boolean): ChargeTier {
            if (!isCharging) return ChargeTier.IDLE
            return when {
                watts < 5.0 -> ChargeTier.TRICKLE
                watts < 15.0 -> ChargeTier.STANDARD
                watts < 30.0 -> ChargeTier.FAST
                watts < 60.0 -> ChargeTier.SUPER_FAST
                else -> ChargeTier.HYPER_FAST
            }
        }
    }
}

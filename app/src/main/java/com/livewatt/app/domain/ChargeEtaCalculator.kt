package com.livewatt.app.domain

import com.livewatt.app.domain.model.BatteryTelemetry
import kotlin.math.roundToLong

/**
 * Computes charging ETA to 100% (preferring BatteryManager.computeChargeTimeRemaining())
 * and to custom targets such as 80% using a CC/CV taper heuristic.
 */
object ChargeEtaCalculator {

    private const val MIN_CHARGING_CURRENT_MA = 100.0
    private const val MAX_REASONABLE_ETA_MINUTES = 24L * 60L
    private const val DEFAULT_FALLBACK_CAPACITY_MAH = 4500.0

    fun estimateMinutesToTarget(
        telemetry: BatteryTelemetry,
        targetPercent: Int,
        effectiveCapacityMah: Double?
    ): Int? {
        if (!telemetry.isCharging || telemetry.isFull) return null
        val clampedTarget = targetPercent.coerceIn(1, 100)
        if (telemetry.levelPercent >= clampedTarget) return null

        // For 100%, prefer the platform's own estimator when it returns a sane value
        if (clampedTarget == 100) {
            val systemMs = telemetry.systemChargeTimeRemainingMs
            if (systemMs != null && systemMs > 0L) {
                val systemMinutes = (systemMs / 60_000.0).roundToLong()
                if (systemMinutes in 1L..MAX_REASONABLE_ETA_MINUTES) {
                    return systemMinutes.toInt()
                }
            }
        }

        val currentMa = telemetry.currentMa
        if (currentMa < MIN_CHARGING_CURRENT_MA) return null

        val capacityMah = effectiveCapacityMah?.takeIf { it >= 500.0 } ?: DEFAULT_FALLBACK_CAPACITY_MAH
        val remainingFraction = (clampedTarget - telemetry.levelPercent) / 100.0
        val remainingMah = capacityMah * remainingFraction

        // Account for lithium-ion constant-voltage taper above 80%
        val taperFactor = when {
            clampedTarget <= 80 -> 1.0
            telemetry.levelPercent >= 80 -> 1.55
            else -> {
                val ccPart = (80 - telemetry.levelPercent).toDouble() / (clampedTarget - telemetry.levelPercent).toDouble()
                val cvPart = 1.0 - ccPart
                ccPart * 1.0 + cvPart * 1.55
            }
        }

        val minutes = ((remainingMah / currentMa) * 60.0 * taperFactor).roundToLong()
        return minutes.takeIf { it in 1L..MAX_REASONABLE_ETA_MINUTES }?.toInt()
    }

    fun formatMinutes(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}

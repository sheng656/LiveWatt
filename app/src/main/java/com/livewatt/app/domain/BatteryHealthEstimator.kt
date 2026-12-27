package com.livewatt.app.domain

import com.livewatt.app.domain.model.BatteryHealthSummary
import com.livewatt.app.domain.model.HealthConfidence

/**
 * Pure-Kotlin battery capacity & health estimator using CHARGE_COUNTER deltas
 * (preferred) or current-time integration across sessions spanning at least 20%.
 */
object BatteryHealthEstimator {

    const val MIN_DELTA_PERCENT = 20
    const val MIN_VALID_CAPACITY_MAH = 500.0
    const val MAX_VALID_CAPACITY_MAH = 20_000.0
    const val MEDIAN_WINDOW_SIZE = 5

    data class SessionEstimate(
        val estimatedCapacityMah: Double,
        val source: String
    )

    fun estimateFromSession(
        deltaLevelPercent: Int,
        startChargeCounterUah: Long?,
        endChargeCounterUah: Long?,
        integratedChargedMah: Double
    ): SessionEstimate? {
        if (deltaLevelPercent < MIN_DELTA_PERCENT) return null

        val fraction = deltaLevelPercent / 100.0
        val counterDeltaMah = if (startChargeCounterUah != null && endChargeCounterUah != null) {
            val deltaUah = endChargeCounterUah - startChargeCounterUah
            if (deltaUah > 0L) deltaUah / 1000.0 else null
        } else {
            null
        }

        val candidateFromCounter = counterDeltaMah?.div(fraction)
        if (candidateFromCounter != null && candidateFromCounter in MIN_VALID_CAPACITY_MAH..MAX_VALID_CAPACITY_MAH) {
            return SessionEstimate(candidateFromCounter, SOURCE_CHARGE_COUNTER)
        }

        val candidateFromIntegration = if (integratedChargedMah > 0.0) {
            integratedChargedMah / fraction
        } else {
            null
        }
        if (candidateFromIntegration != null && candidateFromIntegration in MIN_VALID_CAPACITY_MAH..MAX_VALID_CAPACITY_MAH) {
            return SessionEstimate(candidateFromIntegration, SOURCE_INTEGRATION)
        }

        return null
    }

    fun summarize(
        recentEstimatedCapacitiesMah: List<Double>,
        designCapacityMah: Double?
    ): BatteryHealthSummary {
        val validWindow = recentEstimatedCapacitiesMah
            .filter { it in MIN_VALID_CAPACITY_MAH..MAX_VALID_CAPACITY_MAH }
            .take(MEDIAN_WINDOW_SIZE)

        if (validWindow.isEmpty()) {
            return BatteryHealthSummary(
                estimatedCapacityMah = null,
                designCapacityMah = designCapacityMah,
                healthPercent = null,
                sampleCount = 0,
                confidence = HealthConfidence.NONE
            )
        }

        val medianCapacity = median(validWindow)
        val healthPercent = if (designCapacityMah != null && designCapacityMah in MIN_VALID_CAPACITY_MAH..MAX_VALID_CAPACITY_MAH) {
            ((medianCapacity / designCapacityMah) * 100.0).coerceIn(1.0, 110.0)
        } else {
            null
        }

        val confidence = when {
            validWindow.size >= 4 -> HealthConfidence.HIGH
            validWindow.size >= 2 -> HealthConfidence.MEDIUM
            else -> HealthConfidence.LOW
        }

        return BatteryHealthSummary(
            estimatedCapacityMah = medianCapacity,
            designCapacityMah = designCapacityMah,
            healthPercent = healthPercent,
            sampleCount = validWindow.size,
            confidence = confidence
        )
    }

    internal fun median(values: List<Double>): Double {
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        }
    }

    const val SOURCE_CHARGE_COUNTER = "CHARGE_COUNTER"
    const val SOURCE_INTEGRATION = "INTEGRATION"
}

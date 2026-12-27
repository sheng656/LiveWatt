package com.livewatt.app.domain

import com.livewatt.app.domain.model.HealthConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryHealthEstimatorTest {

    @Test
    fun rejectsSessionsBelow20PercentDelta() {
        val result = BatteryHealthEstimator.estimateFromSession(
            deltaLevelPercent = 19,
            startChargeCounterUah = 1_000_000L,
            endChargeCounterUah = 1_900_000L,
            integratedChargedMah = 900.0
        )
        assertNull(result)
    }

    @Test
    fun prefersChargeCounterOverCurrentIntegration() {
        val result = BatteryHealthEstimator.estimateFromSession(
            deltaLevelPercent = 50,
            startChargeCounterUah = 1_500_000L,
            endChargeCounterUah = 3_800_000L,
            integratedChargedMah = 2_600.0
        )
        assertNotNull(result)
        assertEquals(BatteryHealthEstimator.SOURCE_CHARGE_COUNTER, result!!.source)
        assertEquals(4600.0, result.estimatedCapacityMah, 0.5)
    }

    @Test
    fun fallsBackToIntegrationWhenCounterMissing() {
        val result = BatteryHealthEstimator.estimateFromSession(
            deltaLevelPercent = 40,
            startChargeCounterUah = null,
            endChargeCounterUah = null,
            integratedChargedMah = 1_800.0
        )
        assertNotNull(result)
        assertEquals(BatteryHealthEstimator.SOURCE_INTEGRATION, result!!.source)
        assertEquals(4500.0, result.estimatedCapacityMah, 0.5)
    }

    @Test
    fun summarizesMedianOfLastFiveAndAssignsConfidence() {
        // Contains an extreme outlier (10000 mAh) that median should ignore
        val summary = BatteryHealthEstimator.summarize(
            recentEstimatedCapacitiesMah = listOf(4600.0, 4550.0, 10_000.0, 4650.0, 4580.0, 3000.0),
            designCapacityMah = 5000.0
        )
        assertEquals(5, summary.sampleCount)
        assertEquals(HealthConfidence.HIGH, summary.confidence)
        assertEquals(4600.0, summary.estimatedCapacityMah!!, 0.5)
        assertEquals(92.0, summary.healthPercent!!, 0.1)
    }

    @Test
    fun handlesMissingDesignCapacityGracefully() {
        val summary = BatteryHealthEstimator.summarize(
            recentEstimatedCapacitiesMah = listOf(4500.0, 4520.0),
            designCapacityMah = null
        )
        assertEquals(2, summary.sampleCount)
        assertEquals(HealthConfidence.MEDIUM, summary.confidence)
        assertEquals(4510.0, summary.estimatedCapacityMah!!, 0.5)
        assertNull(summary.healthPercent)
    }
}

package com.livewatt.app.domain

import com.livewatt.app.domain.model.BatteryTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChargeEtaCalculatorTest {

    @Test
    fun returnsNullWhenDischargingOrAlreadyAtTarget() {
        assertNull(
            ChargeEtaCalculator.estimateMinutesToTarget(
                BatteryTelemetry(isCharging = false, levelPercent = 50, currentMa = 3000.0),
                targetPercent = 100,
                effectiveCapacityMah = 5000.0
            )
        )
        assertNull(
            ChargeEtaCalculator.estimateMinutesToTarget(
                BatteryTelemetry(isCharging = true, levelPercent = 80, currentMa = 3000.0),
                targetPercent = 80,
                effectiveCapacityMah = 5000.0
            )
        )
    }

    @Test
    fun prefersSystemRemainingTimeFor100Percent() {
        val eta = ChargeEtaCalculator.estimateMinutesToTarget(
            BatteryTelemetry(
                isCharging = true,
                levelPercent = 50,
                currentMa = 2000.0,
                systemChargeTimeRemainingMs = 42 * 60_000L
            ),
            targetPercent = 100,
            effectiveCapacityMah = 5000.0
        )
        assertEquals(42, eta)
    }

    @Test
    fun estimatesCustom80PercentWithoutSystemFallback() {
        // 50% -> 80% of 5000 mAh = 1500 mAh at 3000 mA = 30 min
        val eta = ChargeEtaCalculator.estimateMinutesToTarget(
            BatteryTelemetry(
                isCharging = true,
                levelPercent = 50,
                currentMa = 3000.0,
                systemChargeTimeRemainingMs = 99 * 60_000L
            ),
            targetPercent = 80,
            effectiveCapacityMah = 5000.0
        )
        assertNotNull(eta)
        assertEquals(30, eta)
    }

    @Test
    fun formatsMinutesNicely() {
        assertEquals("45m", ChargeEtaCalculator.formatMinutes(45))
        assertEquals("1h", ChargeEtaCalculator.formatMinutes(60))
        assertEquals("1h 15m", ChargeEtaCalculator.formatMinutes(75))
    }
}

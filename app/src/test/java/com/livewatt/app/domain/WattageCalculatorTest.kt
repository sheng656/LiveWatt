package com.livewatt.app.domain

import com.livewatt.app.domain.model.CalibrationSettings
import com.livewatt.app.domain.model.ChargeTier
import com.livewatt.app.domain.model.PlugSource
import com.livewatt.app.domain.model.PolarityMode
import com.livewatt.app.domain.model.RawBatterySnapshot
import com.livewatt.app.domain.model.UnitMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WattageCalculatorTest {

    @Test
    fun calculatesMicroampsChargingWattsAccurately() {
        val calc = WattageCalculator()
        val raw = RawBatterySnapshot(
            currentNowRaw = 5_000_000L, // 5000 mA
            voltageMv = 4_000, // 4.0 V
            temperatureTenthsC = 345,
            levelPercent = 50,
            isCharging = true,
            plugSource = PlugSource.AC
        )

        val result = calc.calculate(raw, CalibrationSettings(smoothingEnabled = false))

        assertTrue(result.detectedUnitWasMicroamps)
        assertFalse(result.polarityWasInverted)
        assertEquals(20.0, result.watts, 0.01)
        assertEquals(5000.0, result.currentMa, 0.1)
        assertEquals(34.5, result.temperatureC, 0.01)
        assertEquals(ChargeTier.FAST, result.chargeTier)
    }

    @Test
    fun autoDetectsMilliampsAndInvertedPolarity() {
        val calc = WattageCalculator()
        val raw = RawBatterySnapshot(
            currentNowRaw = -3_000L, // inverted mA reading
            voltageMv = 4_200,
            isCharging = true,
            plugSource = PlugSource.AC
        )

        val result = calc.calculate(raw, CalibrationSettings(unitMode = UnitMode.AUTO, polarityMode = PolarityMode.AUTO, smoothingEnabled = false))

        assertFalse(result.detectedUnitWasMicroamps)
        assertTrue(result.polarityWasInverted)
        assertEquals(12.6, result.watts, 0.01)
        assertEquals(ChargeTier.STANDARD, result.chargeTier)
    }

    @Test
    fun appliesDualCellMultiplier() {
        val calc = WattageCalculator()
        val raw = RawBatterySnapshot(
            currentNowRaw = 4_500_000L,
            voltageMv = 4_400,
            isCharging = true,
            plugSource = PlugSource.AC
        )

        val result = calc.calculate(
            raw,
            CalibrationSettings(dualCellMultiplier = true, smoothingEnabled = false)
        )

        assertEquals(39.6, result.watts, 0.05)
        assertEquals(ChargeTier.SUPER_FAST, result.chargeTier)
    }

    @Test
    fun smoothsReadingsAndResetsPeakOnUnplug() {
        val calc = WattageCalculator(emaAlpha = 0.5)
        val first = calc.calculate(
            RawBatterySnapshot(currentNowRaw = 10_000_000L, voltageMv = 4_000, isCharging = true),
            CalibrationSettings(smoothingEnabled = true)
        )
        assertEquals(40.0, first.watts, 0.01)
        assertEquals(40.0, first.peakSessionWatts, 0.01)

        val second = calc.calculate(
            RawBatterySnapshot(currentNowRaw = 5_000_000L, voltageMv = 4_000, isCharging = true),
            CalibrationSettings(smoothingEnabled = true)
        )
        assertEquals(30.0, second.watts, 0.01)
        assertEquals(40.0, second.peakSessionWatts, 0.01)

        val unplugged = calc.calculate(
            RawBatterySnapshot(currentNowRaw = -500_000L, voltageMv = 3_900, isCharging = false),
            CalibrationSettings(smoothingEnabled = true)
        )
        assertEquals(0.0, unplugged.peakSessionWatts, 0.01)
        assertEquals(ChargeTier.IDLE, unplugged.chargeTier)
    }

    @Test
    fun classifiesChargeTiers() {
        assertEquals(ChargeTier.IDLE, WattageCalculator.classifyTier(30.0, isCharging = false))
        assertEquals(ChargeTier.TRICKLE, WattageCalculator.classifyTier(3.2, isCharging = true))
        assertEquals(ChargeTier.STANDARD, WattageCalculator.classifyTier(10.0, isCharging = true))
        assertEquals(ChargeTier.FAST, WattageCalculator.classifyTier(25.0, isCharging = true))
        assertEquals(ChargeTier.SUPER_FAST, WattageCalculator.classifyTier(45.0, isCharging = true))
        assertEquals(ChargeTier.HYPER_FAST, WattageCalculator.classifyTier(65.0, isCharging = true))
    }
}

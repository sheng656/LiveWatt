package com.livewatt.app.domain

import com.livewatt.app.domain.model.AlarmSettings
import com.livewatt.app.domain.model.BatteryTelemetry
import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmEvaluatorTest {

    @Test
    fun ignoresAllAlarmsWhenNotPro() {
        val evaluator = AlarmEvaluator { 1_000L }
        val settings = AlarmSettings(chargeLimitEnabled = true, chargeLimitPercent = 80, tempAlarmEnabled = true, tempThresholdC = 40.0)
        val telemetry = BatteryTelemetry(isCharging = true, levelPercent = 90, temperatureC = 45.0)

        assertEquals(AlarmEvent.NONE, evaluator.evaluate(telemetry, settings, isProUnlocked = false))
    }

    @Test
    fun chargeLimitFiresOncePerSessionAndRearmsOnDropOrUnplug() {
        var now = 0L
        val evaluator = AlarmEvaluator { now }
        val settings = AlarmSettings(chargeLimitEnabled = true, chargeLimitPercent = 80)

        val at80 = BatteryTelemetry(isCharging = true, levelPercent = 80, temperatureC = 32.0)
        assertEquals(AlarmEvent.CHARGE_LIMIT_REACHED, evaluator.evaluate(at80, settings, true))
        assertEquals(AlarmEvent.NONE, evaluator.evaluate(at80, settings, true))

        // Drop 3% below threshold to re-arm
        val at77 = at80.copy(levelPercent = 77)
        assertEquals(AlarmEvent.NONE, evaluator.evaluate(at77, settings, true))
        assertEquals(AlarmEvent.CHARGE_LIMIT_REACHED, evaluator.evaluate(at80, settings, true))

        // Unplugging resets session state
        assertEquals(AlarmEvent.NONE, evaluator.evaluate(at80.copy(isCharging = false), settings, true))
        assertEquals(AlarmEvent.CHARGE_LIMIT_REACHED, evaluator.evaluate(at80, settings, true))
    }

    @Test
    fun highTempAlarmHasPriorityAndRespectsCooldown() {
        var now = 10_000L
        val evaluator = AlarmEvaluator { now }
        val settings = AlarmSettings(
            chargeLimitEnabled = true,
            chargeLimitPercent = 80,
            tempAlarmEnabled = true,
            tempThresholdC = 40.0
        )

        val hotAndFull = BatteryTelemetry(isCharging = true, levelPercent = 82, temperatureC = 41.5)
        assertEquals(AlarmEvent.HIGH_TEMPERATURE, evaluator.evaluate(hotAndFull, settings, true))

        // During cooldown, charge limit can still fire if not yet fired
        now += 60_000L
        assertEquals(AlarmEvent.CHARGE_LIMIT_REACHED, evaluator.evaluate(hotAndFull, settings, true))
        assertEquals(AlarmEvent.NONE, evaluator.evaluate(hotAndFull, settings, true))

        // After 5-minute cooldown, high temp re-triggers
        now += AlarmEvaluator.TEMP_COOLDOWN_MS
        assertEquals(AlarmEvent.HIGH_TEMPERATURE, evaluator.evaluate(hotAndFull, settings, true))
    }
}

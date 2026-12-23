package com.livewatt.app.domain

import com.livewatt.app.domain.model.AlarmSettings
import com.livewatt.app.domain.model.BatteryTelemetry

enum class AlarmEvent {
    NONE,
    CHARGE_LIMIT_REACHED,
    HIGH_TEMPERATURE
}

/**
 * Stateless-friendly alarm trigger evaluator with hysteresis and cooldown so alarms
 * do not spam users on noisy battery level or temperature readings.
 */
class AlarmEvaluator(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private var chargeLimitFiredForSession = false
    private var lastTempAlarmAtMs: Long? = null

    fun evaluate(
        telemetry: BatteryTelemetry,
        settings: AlarmSettings,
        isProUnlocked: Boolean
    ): AlarmEvent {
        if (!isProUnlocked) {
            return AlarmEvent.NONE
        }

        if (!telemetry.isCharging) {
            resetSession()
            return AlarmEvent.NONE
        }

        val now = clockMs()

        // Re-arm charge limit if battery drops at least 3% below target while plugged in
        if (telemetry.levelPercent <= settings.chargeLimitPercent - CHARGE_REARM_HYSTERESIS_PERCENT) {
            chargeLimitFiredForSession = false
        }

        // Re-arm temperature alarm when battery cools at least 2°C below threshold
        if (telemetry.temperatureC <= settings.tempThresholdC - TEMP_REARM_HYSTERESIS_C) {
            lastTempAlarmAtMs = null
        }

        // High temperature takes safety priority over charge limit
        if (settings.tempAlarmEnabled && telemetry.temperatureC >= settings.tempThresholdC) {
            val lastFired = lastTempAlarmAtMs
            if (lastFired == null || (now - lastFired) >= TEMP_COOLDOWN_MS) {
                lastTempAlarmAtMs = now
                return AlarmEvent.HIGH_TEMPERATURE
            }
        }

        if (settings.chargeLimitEnabled &&
            !chargeLimitFiredForSession &&
            telemetry.levelPercent >= settings.chargeLimitPercent
        ) {
            chargeLimitFiredForSession = true
            return AlarmEvent.CHARGE_LIMIT_REACHED
        }

        return AlarmEvent.NONE
    }

    fun acknowledgeTempCooldown() {
        lastTempAlarmAtMs = clockMs()
    }

    fun resetSession() {
        chargeLimitFiredForSession = false
        lastTempAlarmAtMs = null
    }

    companion object {
        const val CHARGE_REARM_HYSTERESIS_PERCENT = 3
        const val TEMP_REARM_HYSTERESIS_C = 2.0
        const val TEMP_COOLDOWN_MS = 5 * 60 * 1000L
    }
}

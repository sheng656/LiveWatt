package com.livewatt.app.data.repository

import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.PlugSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargingSessionLogicTest {

    @Test
    fun discardsMicroSessionUnder30sWithNoLevelGain() {
        val tracker = ChargingSessionTracker()

        val start = tracker.onTelemetry(
            BatteryTelemetry(timestampMillis = 0L, watts = 15.0, levelPercent = 50, isCharging = true, plugSource = PlugSource.AC)
        )
        assertTrue(start is ChargingSessionTracker.Action.StartSession)

        val end = tracker.onTelemetry(
            BatteryTelemetry(timestampMillis = 12_000L, watts = 0.0, levelPercent = 50, isCharging = false)
        )
        assertTrue(end is ChargingSessionTracker.Action.FinalizeSession)
        assertFalse((end as ChargingSessionTracker.Action.FinalizeSession).keepSession)
    }

    @Test
    fun keepsValidSessionAndTracksPeakAverageAndInterval() {
        val tracker = ChargingSessionTracker(sampleIntervalMs = 5_000L, minDurationMs = 30_000L)

        tracker.onTelemetry(BatteryTelemetry(timestampMillis = 0L, watts = 20.0, temperatureC = 30.0, levelPercent = 40, isCharging = true))

        // Too soon for a new sample
        val skip = tracker.onTelemetry(BatteryTelemetry(timestampMillis = 2_000L, watts = 45.0, temperatureC = 32.0, levelPercent = 40, isCharging = true))
        assertTrue(skip is ChargingSessionTracker.Action.None)

        // Interval reached -> record sample
        val sample = tracker.onTelemetry(BatteryTelemetry(timestampMillis = 5_000L, watts = 40.0, temperatureC = 35.0, levelPercent = 41, isCharging = true))
        assertTrue(sample is ChargingSessionTracker.Action.RecordSample)

        val finalAction = tracker.onTelemetry(BatteryTelemetry(timestampMillis = 40_000L, watts = 0.0, levelPercent = 42, isCharging = false))
            as ChargingSessionTracker.Action.FinalizeSession

        assertTrue(finalAction.keepSession)
        assertEquals(45.0, finalAction.state.peakWatts, 0.01)
        assertEquals(30.0, finalAction.state.averageWatts, 0.01) // (20 + 40) / 2
        assertEquals(35.0, finalAction.state.peakTempC, 0.01)
        assertEquals(41, finalAction.state.endLevel)
    }
}

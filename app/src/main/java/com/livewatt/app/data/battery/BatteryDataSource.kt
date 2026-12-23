package com.livewatt.app.data.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.livewatt.app.debug.DebugSimulator
import com.livewatt.app.domain.model.BatteryHealthStatus
import com.livewatt.app.domain.model.PlugSource
import com.livewatt.app.domain.model.RawBatterySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Streams raw battery telemetry every second by combining sticky ACTION_BATTERY_CHANGED
 * extras with real-time BatteryManager current register reads.
 */
class BatteryDataSource(
    private val context: Context,
    scope: CoroutineScope
) {
    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private val _rawSnapshots = MutableStateFlow(readSnapshot())
    val rawSnapshots: StateFlow<RawBatterySnapshot> = _rawSnapshots.asStateFlow()

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                _rawSnapshots.value = resolveSnapshot(intent)
            }
        }
    }

    init {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(batteryReceiver, filter)
        }

        scope.launch {
            while (isActive) {
                _rawSnapshots.value = readSnapshot()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun readSnapshot(): RawBatterySnapshot {
        val stickyIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return resolveSnapshot(stickyIntent)
    }

    private fun resolveSnapshot(intent: Intent?): RawBatterySnapshot {
        // Debug builds can inject synthetic charging/overheat snapshots; release always returns null
        DebugSimulator.overrideSnapshot.value?.let { simulated ->
            return simulated.copy(timestampMillis = System.currentTimeMillis())
        }

        val currentNow = batteryManager
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            .toLong()
        val currentAvg = batteryManager
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            .toLong()

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tempTenthsC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) ?: 250
        val rawLevel = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val rawScale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
        val levelPercent = ((rawLevel * 100f) / rawScale).toInt().coerceIn(0, 100)

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val isCharging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL

        val plugSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> PlugSource.AC
            BatteryManager.BATTERY_PLUGGED_USB -> PlugSource.USB
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> PlugSource.WIRELESS
            BatteryManager.BATTERY_PLUGGED_DOCK -> PlugSource.DOCK
            else -> PlugSource.NONE
        }

        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealthStatus.GOOD
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealthStatus.OVERHEAT
            BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealthStatus.DEAD
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealthStatus.OVER_VOLTAGE
            BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealthStatus.COLD
            else -> BatteryHealthStatus.UNKNOWN
        }

        return RawBatterySnapshot(
            timestampMillis = System.currentTimeMillis(),
            currentNowRaw = currentNow,
            currentAverageRaw = currentAvg,
            voltageMv = voltageMv,
            temperatureTenthsC = tempTenthsC,
            levelPercent = levelPercent,
            isCharging = isCharging,
            isFull = isFull,
            plugSource = plugSource,
            health = health
        )
    }

    fun release() {
        runCatching { context.unregisterReceiver(batteryReceiver) }
    }

    companion object {
        const val POLL_INTERVAL_MS = 1000L
    }
}

package com.livewatt.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.livewatt.app.LiveWattApp
import com.livewatt.app.MainActivity
import com.livewatt.app.R
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.domain.model.formatTemperature
import com.livewatt.app.domain.model.tempUnitSymbol
import com.livewatt.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Opt-in foreground service running strictly while the device is plugged in to record
 * complete charging curves and fire 80% / high-temperature alarms reliably in the background.
 */
class ChargingMonitorService : LifecycleService() {

    private var hasSeenCharging = false

    override fun onCreate() {
        super.onCreate()
        val container = (application as LiveWattApp).container
        container.alarmController.ensureChannels()

        val initial = container.telemetry.value
        val prefs = container.preferencesState.value
        startInForeground(buildNotification(initial, prefs.tempUnit))

        lifecycleScope.launch {
            combine(
                container.telemetry,
                container.preferencesState
            ) { telemetry, preferences -> telemetry to preferences }
                .collect { (telemetry, preferences) ->
                    if (telemetry.isCharging) {
                        hasSeenCharging = true
                    }

                    container.sessionRecorder.onTelemetry(telemetry)
                    container.alarmController.evaluateAndNotify(
                        telemetry = telemetry,
                        settings = preferences.alarms,
                        tempUnit = preferences.tempUnit,
                        isProUnlocked = preferences.isProUnlocked
                    )
                    WidgetUpdater.updateAll(this@ChargingMonitorService, force = false)

                    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    runCatching {
                        manager.notify(
                            AlarmController.MONITOR_NOTIFICATION_ID,
                            buildNotification(telemetry, preferences.tempUnit)
                        )
                    }

                    if (hasSeenCharging && !telemetry.isCharging) {
                        container.sessionRecorder.finalizeActiveSession()
                        container.alarmController.stopAlarm(resetSession = true)
                        stopSelf()
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP_MONITOR) {
            val container = (application as LiveWattApp).container
            container.alarmController.stopAlarm(resetSession = true)
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun startInForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            AlarmController.MONITOR_NOTIFICATION_ID,
            notification,
            type
        )
    }

    private fun buildNotification(telemetry: BatteryTelemetry, tempUnit: TempUnit): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            201,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            202,
            Intent(this, ChargingMonitorService::class.java).apply {
                action = ACTION_STOP_MONITOR
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val tempValue = formatTemperature(telemetry.temperatureC, tempUnit)
        val title = String.format(
            Locale.US,
            "%.1f W  ·  %d%%  ·  %.1f%s",
            telemetry.watts.coerceAtLeast(0.0),
            telemetry.levelPercent,
            tempValue,
            tempUnitSymbol(tempUnit)
        )
        val content = if (telemetry.isCharging) {
            getString(R.string.monitor_notif_charging, telemetry.peakSessionWatts)
        } else {
            getString(R.string.monitor_notif_waiting)
        }

        return NotificationCompat.Builder(this, AlarmController.CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .build()
    }

    companion object {
        const val ACTION_STOP_MONITOR = "com.livewatt.app.ACTION_STOP_MONITOR"
    }
}

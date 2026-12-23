package com.livewatt.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.livewatt.app.MainActivity
import com.livewatt.app.R
import com.livewatt.app.domain.AlarmEvaluator
import com.livewatt.app.domain.AlarmEvent
import com.livewatt.app.domain.model.AlarmSettings
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.domain.model.formatTemperature
import com.livewatt.app.domain.model.tempUnitSymbol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class AlarmController(private val context: Context) {

    private val evaluator = AlarmEvaluator()
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var activeRingtone: Ringtone? = null

    private val _activeAlert = MutableStateFlow(AlarmEvent.NONE)
    val activeAlert: StateFlow<AlarmEvent> = _activeAlert.asStateFlow()

    init {
        ensureChannels()
    }

    fun evaluateAndNotify(
        telemetry: BatteryTelemetry,
        settings: AlarmSettings,
        tempUnit: TempUnit,
        isProUnlocked: Boolean
    ): AlarmEvent {
        val event = evaluator.evaluate(telemetry, settings, isProUnlocked)
        if (event != AlarmEvent.NONE) {
            triggerAlarm(
                event = event,
                levelPercent = telemetry.levelPercent,
                tempC = telemetry.temperatureC,
                tempUnit = tempUnit,
                overrideSilentMode = settings.overrideSilentMode
            )
        } else if (!telemetry.isCharging && _activeAlert.value != AlarmEvent.NONE) {
            stopAlarm(resetSession = true)
        }
        return event
    }

    fun triggerTestAlarm(overrideSilentMode: Boolean, tempUnit: TempUnit) {
        triggerAlarm(
            event = AlarmEvent.CHARGE_LIMIT_REACHED,
            levelPercent = 80,
            tempC = 34.5,
            tempUnit = tempUnit,
            overrideSilentMode = overrideSilentMode,
            isTest = true
        )
    }

    fun triggerAlarm(
        event: AlarmEvent,
        levelPercent: Int,
        tempC: Double,
        tempUnit: TempUnit,
        overrideSilentMode: Boolean,
        isTest: Boolean = false
    ) {
        if (event == AlarmEvent.NONE) return
        _activeAlert.value = event

        playRingtone(overrideSilentMode)
        startVibration()

        val title = when (event) {
            AlarmEvent.CHARGE_LIMIT_REACHED ->
                if (isTest) context.getString(R.string.alarm_test_title)
                else context.getString(R.string.alarm_charge_limit_title, levelPercent)
            AlarmEvent.HIGH_TEMPERATURE -> {
                val formatted = String.format(Locale.US, "%.1f%s", formatTemperature(tempC, tempUnit), tempUnitSymbol(tempUnit))
                context.getString(R.string.alarm_high_temp_title, formatted)
            }
            AlarmEvent.NONE -> return
        }

        val body = when (event) {
            AlarmEvent.CHARGE_LIMIT_REACHED -> context.getString(R.string.alarm_charge_limit_body)
            AlarmEvent.HIGH_TEMPERATURE -> context.getString(R.string.alarm_high_temp_body)
            AlarmEvent.NONE -> return
        }

        val openIntent = PendingIntent.getActivity(
            context,
            101,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = PendingIntent.getBroadcast(
            context,
            102,
            Intent(context, PowerConnectionReceiver::class.java).apply {
                action = ACTION_DISMISS_ALARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_bolt)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .setDeleteIntent(dismissIntent)
            .addAction(0, context.getString(R.string.action_dismiss), dismissIntent)
            .build()

        runCatching { notificationManager.notify(ALERT_NOTIFICATION_ID, notification) }
    }

    fun stopAlarm(resetSession: Boolean = false) {
        runCatching {
            activeRingtone?.stop()
            activeRingtone = null
        }
        runCatching {
            val vibrator = resolveVibrator()
            vibrator?.cancel()
        }
        runCatching { notificationManager.cancel(ALERT_NOTIFICATION_ID) }

        if (_activeAlert.value == AlarmEvent.HIGH_TEMPERATURE && !resetSession) {
            evaluator.acknowledgeTempCooldown()
        }
        _activeAlert.value = AlarmEvent.NONE
        if (resetSession) {
            evaluator.resetSession()
        }
    }

    private fun playRingtone(overrideSilentMode: Boolean) {
        runCatching {
            activeRingtone?.stop()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
            val usage = if (overrideSilentMode) {
                AudioAttributes.USAGE_ALARM
            } else {
                AudioAttributes.USAGE_NOTIFICATION_EVENT
            }
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.play()
            activeRingtone = ringtone
        }
    }

    private fun startVibration() {
        runCatching {
            val vibrator = resolveVibrator() ?: return
            val pattern = longArrayOf(0L, 450L, 250L, 450L, 600L)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun ensureChannels() {
        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            context.getString(R.string.channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_monitor_desc)
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alerts_desc)
            // Audio/vibration is handled manually by AlarmController so silent-override works reliably
            setSound(null, null)
            enableVibration(false)
        }

        notificationManager.createNotificationChannel(monitorChannel)
        notificationManager.createNotificationChannel(alertChannel)
    }

    companion object {
        const val CHANNEL_MONITOR = "livewatt_monitor"
        const val CHANNEL_ALERTS = "livewatt_alerts"
        const val MONITOR_NOTIFICATION_ID = 1001
        const val ALERT_NOTIFICATION_ID = 1002
        const val ACTION_DISMISS_ALARM = "com.livewatt.app.ACTION_DISMISS_ALARM"
    }
}

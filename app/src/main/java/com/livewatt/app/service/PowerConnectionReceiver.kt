package com.livewatt.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.livewatt.app.LiveWattApp
import com.livewatt.app.MainActivity
import com.livewatt.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PowerConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? LiveWattApp ?: return
        val container = app.container

        when (action) {
            AlarmController.ACTION_DISMISS_ALARM -> {
                container.alarmController.stopAlarm(resetSession = false)
            }

            Intent.ACTION_POWER_DISCONNECTED -> {
                container.alarmController.stopAlarm(resetSession = true)
                WidgetUpdater.updateAll(context, force = true)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        container.sessionRecorder.finalizeActiveSession()
                        context.stopService(Intent(context, ChargingMonitorService::class.java))
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            Intent.ACTION_POWER_CONNECTED -> {
                WidgetUpdater.updateAll(context, force = true)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val prefs = container.preferencesRepository.preferences.first()
                        if (prefs.autoLaunchEnabled && Settings.canDrawOverlays(context)) {
                            val launchIntent = Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                putExtra(MainActivity.EXTRA_AUTO_LAUNCHED, true)
                            }
                            runCatching { context.startActivity(launchIntent) }
                        }

                        val shouldStartMonitor = prefs.alarms.backgroundMonitorEnabled ||
                            (prefs.isProUnlocked && (prefs.alarms.chargeLimitEnabled || prefs.alarms.tempAlarmEnabled))

                        if (shouldStartMonitor) {
                            val serviceIntent = Intent(context, ChargingMonitorService::class.java)
                            // OEM battery savers may throw ForegroundServiceStartNotAllowedException
                            runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}

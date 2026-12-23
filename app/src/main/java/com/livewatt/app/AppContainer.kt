package com.livewatt.app

import android.content.Context
import com.livewatt.app.billing.BillingManager
import com.livewatt.app.data.battery.BatteryDataSource
import com.livewatt.app.data.db.LiveWattDatabase
import com.livewatt.app.data.prefs.PreferencesRepository
import com.livewatt.app.data.repository.ChargingSessionRecorder
import com.livewatt.app.debug.DebugSimulator
import com.livewatt.app.domain.WattageCalculator
import com.livewatt.app.domain.model.AppPreferences
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.service.AlarmController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val preferencesRepository = PreferencesRepository(context)
    val database = LiveWattDatabase.getInstance(context)
    val chargingDao = database.chargingDao()
    val sessionRecorder = ChargingSessionRecorder(chargingDao)
    val alarmController = AlarmController(context)
    val batteryDataSource = BatteryDataSource(context, appScope)
    val billingManager = BillingManager(context, preferencesRepository, appScope)

    private val wattageCalculator = WattageCalculator()

    val preferencesState: StateFlow<AppPreferences> = combine(
        preferencesRepository.preferences,
        DebugSimulator.proOverride
    ) { prefs, debugPro ->
        if (debugPro != null) prefs.copy(isProUnlocked = debugPro) else prefs
    }.stateIn(
        scope = appScope,
        started = SharingStarted.Eagerly,
        initialValue = AppPreferences()
    )

    val telemetry: StateFlow<BatteryTelemetry> = combine(
        batteryDataSource.rawSnapshots,
        preferencesState,
        DebugSimulator.overrideSnapshot
    ) { raw, prefs, debugSnapshot ->
        val effectiveRaw = debugSnapshot?.copy(timestampMillis = System.currentTimeMillis()) ?: raw
        wattageCalculator.calculate(effectiveRaw, prefs.calibration)
    }.stateIn(
        scope = appScope,
        started = SharingStarted.Eagerly,
        initialValue = BatteryTelemetry()
    )

    init {
        billingManager.startConnection()
    }
}

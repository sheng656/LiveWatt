package com.livewatt.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.livewatt.app.billing.BillingManager
import com.livewatt.app.domain.model.AccentPalette
import com.livewatt.app.ui.screens.AlarmsScreen
import com.livewatt.app.ui.screens.DashboardScreen
import com.livewatt.app.ui.screens.HealthScreen
import com.livewatt.app.ui.screens.HistoryScreen
import com.livewatt.app.ui.screens.PaywallSheet
import com.livewatt.app.ui.screens.SettingsScreen
import com.livewatt.app.ui.theme.LiveWattTheme
import com.livewatt.app.widget.WidgetUpdater
import kotlinx.coroutines.launch

private enum class Screen {
    DASHBOARD,
    HEALTH,
    HISTORY,
    ALARMS,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK)
        )

        val container = (application as LiveWattApp).container
        val launchedFromCharger = intent?.getBooleanExtra(EXTRA_AUTO_LAUNCHED, false) == true

        setContent {
            val scope = rememberCoroutineScope()
            val telemetry by container.telemetry.collectAsState()
            val preferences by container.preferencesState.collectAsState()
            val sparkline by container.sessionRecorder.sparklineWatts.collectAsState()
            val activeSessionStats by container.sessionRecorder.activeSessionStats.collectAsState()
            val designCapacityInfo by container.designCapacityInfo.collectAsState()
            val healthSummary by container.batteryHealthSummary.collectAsState()
            val activeAlert by container.alarmController.activeAlert.collectAsState()
            val formattedPrice by container.billingManager.formattedPrice.collectAsState()
            val billingStatus by container.billingManager.statusMessage.collectAsState()

            var currentScreen by remember { mutableStateOf(Screen.DASHBOARD) }
            var immersiveMode by remember { mutableStateOf(launchedFromCharger) }
            var showPaywall by remember { mutableStateOf(false) }

            val effectiveAccent = if (preferences.accentPalette.isPro && !preferences.isProUnlocked) {
                AccentPalette.PURE_WHITE
            } else {
                preferences.accentPalette
            }
            val accentColor = Color(effectiveAccent.hexColor)

            // Record live samples and evaluate foreground alarms while app is open
            LaunchedEffect(telemetry, preferences.alarms, preferences.tempUnit, preferences.isProUnlocked) {
                container.sessionRecorder.onTelemetry(telemetry)
                container.alarmController.evaluateAndNotify(
                    telemetry = telemetry,
                    settings = preferences.alarms,
                    tempUnit = preferences.tempUnit,
                    isProUnlocked = preferences.isProUnlocked
                )
                WidgetUpdater.updateAll(this@MainActivity, force = false)
            }

            // Keep OLED awake while plugged in or user enabled always-on
            LaunchedEffect(telemetry.isCharging, preferences.keepScreenOnAlways, currentScreen) {
                val keepOn = currentScreen == Screen.DASHBOARD &&
                    (telemetry.isCharging || preferences.keepScreenOnAlways)
                if (keepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Toggle system bars cleanly when entering/exiting pure-black photography mode
            LaunchedEffect(immersiveMode, currentScreen) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (immersiveMode && currentScreen == Screen.DASHBOARD) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            LaunchedEffect(billingStatus) {
                when (billingStatus) {
                    BillingManager.BillingStatus.Purchased -> {
                        showPaywall = false
                        Toast.makeText(this@MainActivity, R.string.billing_purchased, Toast.LENGTH_SHORT).show()
                        container.billingManager.clearStatus()
                    }
                    BillingManager.BillingStatus.Restored -> {
                        showPaywall = false
                        Toast.makeText(this@MainActivity, R.string.billing_restored, Toast.LENGTH_SHORT).show()
                        container.billingManager.clearStatus()
                    }
                    BillingManager.BillingStatus.NothingToRestore -> {
                        Toast.makeText(this@MainActivity, R.string.billing_nothing_to_restore, Toast.LENGTH_SHORT).show()
                        container.billingManager.clearStatus()
                    }
                    BillingManager.BillingStatus.Pending -> {
                        Toast.makeText(this@MainActivity, R.string.billing_pending, Toast.LENGTH_SHORT).show()
                        container.billingManager.clearStatus()
                    }
                    BillingManager.BillingStatus.StoreUnavailable -> {
                        Toast.makeText(this@MainActivity, R.string.billing_unavailable, Toast.LENGTH_SHORT).show()
                        container.billingManager.clearStatus()
                    }
                    BillingManager.BillingStatus.Idle -> Unit
                }
            }

            LiveWattTheme(accentPalette = effectiveAccent) {
                when (currentScreen) {
                    Screen.DASHBOARD -> DashboardScreen(
                        telemetry = telemetry,
                        preferences = preferences,
                        sparklineWatts = sparkline,
                        activeSessionStats = activeSessionStats,
                        effectiveCapacityMah = healthSummary.estimatedCapacityMah ?: designCapacityInfo.capacityMah,
                        activeAlert = activeAlert,
                        immersiveMode = immersiveMode,
                        onToggleImmersive = { immersiveMode = !immersiveMode },
                        onSelectTheme = { scope.launch { container.preferencesRepository.setSelectedTheme(it) } },
                        onSelectAccent = { scope.launch { container.preferencesRepository.setAccentPalette(it) } },
                        onOpenHealth = { currentScreen = Screen.HEALTH },
                        onOpenHistory = { currentScreen = Screen.HISTORY },
                        onOpenAlarms = { currentScreen = Screen.ALARMS },
                        onOpenSettings = { currentScreen = Screen.SETTINGS },
                        onOpenPaywall = { showPaywall = true },
                        onDismissAlert = { container.alarmController.stopAlarm(resetSession = false) }
                    )

                    Screen.HEALTH -> HealthScreen(
                        telemetry = telemetry,
                        preferences = preferences,
                        designCapacityInfo = designCapacityInfo,
                        healthSummary = healthSummary,
                        healthSamplesFlow = container.healthSamples,
                        activeSessionStats = activeSessionStats,
                        accentColor = accentColor,
                        onSetManualDesignCapacity = { scope.launch { container.preferencesRepository.setManualDesignCapacityMah(it) } },
                        onOpenPaywall = { showPaywall = true },
                        onBack = { currentScreen = Screen.DASHBOARD }
                    )

                    Screen.HISTORY -> HistoryScreen(
                        dao = container.chargingDao,
                        tempUnit = preferences.tempUnit,
                        accentColor = accentColor,
                        isProUnlocked = preferences.isProUnlocked,
                        onDeleteSession = { id -> scope.launch { container.chargingDao.deleteSession(id) } },
                        onOpenPaywall = { showPaywall = true },
                        onBack = { currentScreen = Screen.DASHBOARD }
                    )

                    Screen.ALARMS -> AlarmsScreen(
                        preferences = preferences,
                        accentColor = accentColor,
                        onSetChargeLimitEnabled = { scope.launch { container.preferencesRepository.setChargeLimitEnabled(it) } },
                        onSetChargeLimitPercent = { scope.launch { container.preferencesRepository.setChargeLimitPercent(it) } },
                        onSetTempAlarmEnabled = { scope.launch { container.preferencesRepository.setTempAlarmEnabled(it) } },
                        onSetTempThresholdC = { scope.launch { container.preferencesRepository.setTempThresholdC(it) } },
                        onSetOverrideSilent = { scope.launch { container.preferencesRepository.setOverrideSilentMode(it) } },
                        onSetBackgroundMonitor = { scope.launch { container.preferencesRepository.setBackgroundMonitorEnabled(it) } },
                        onTestAlarm = {
                            container.alarmController.triggerTestAlarm(
                                overrideSilentMode = preferences.alarms.overrideSilentMode,
                                tempUnit = preferences.tempUnit
                            )
                        },
                        onOpenPaywall = { showPaywall = true },
                        onBack = { currentScreen = Screen.DASHBOARD }
                    )

                    Screen.SETTINGS -> SettingsScreen(
                        container = container,
                        preferences = preferences,
                        accentColor = accentColor,
                        onSetUnitMode = { scope.launch { container.preferencesRepository.setUnitMode(it) } },
                        onSetPolarityMode = { scope.launch { container.preferencesRepository.setPolarityMode(it) } },
                        onSetDualCell = { scope.launch { container.preferencesRepository.setDualCellMultiplier(it) } },
                        onSetSmoothing = { scope.launch { container.preferencesRepository.setSmoothingEnabled(it) } },
                        onSetTempUnit = { scope.launch { container.preferencesRepository.setTempUnit(it) } },
                        onSetAutoLaunch = { scope.launch { container.preferencesRepository.setAutoLaunchEnabled(it) } },
                        onSetDimMode = { scope.launch { container.preferencesRepository.setDimScreenMode(it) } },
                        onSetKeepScreenOnAlways = { scope.launch { container.preferencesRepository.setKeepScreenOnAlways(it) } },
                        onSetTierColorEnabled = { scope.launch { container.preferencesRepository.setTierColorEnabled(it) } },
                        onSetClockOverlayEnabled = { scope.launch { container.preferencesRepository.setClockOverlayEnabled(it) } },
                        onSetClockShowSeconds = { scope.launch { container.preferencesRepository.setClockShowSeconds(it) } },
                        onSetClockPosition = { scope.launch { container.preferencesRepository.setClockPosition(it) } },
                        onSetClockScale = { scope.launch { container.preferencesRepository.setClockScale(it) } },
                        onRestorePurchases = { container.billingManager.queryExistingPurchases(showRestoreFeedback = true) },
                        onOpenPaywall = { showPaywall = true },
                        onBack = { currentScreen = Screen.DASHBOARD }
                    )
                }

                if (showPaywall) {
                    PaywallSheet(
                        formattedPrice = formattedPrice,
                        accentColor = accentColor,
                        onPurchaseClick = { container.billingManager.launchPurchaseFlow(this@MainActivity) },
                        onRestoreClick = { container.billingManager.queryExistingPurchases(showRestoreFeedback = true) },
                        onDismiss = { showPaywall = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val container = (application as LiveWattApp).container
        container.billingManager.queryExistingPurchases(showRestoreFeedback = false)
    }

    companion object {
        const val EXTRA_AUTO_LAUNCHED = "extra_auto_launched"
    }
}

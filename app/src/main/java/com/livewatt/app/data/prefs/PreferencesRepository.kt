package com.livewatt.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.livewatt.app.domain.model.AccentPalette
import com.livewatt.app.domain.model.AlarmSettings
import com.livewatt.app.domain.model.AppPreferences
import com.livewatt.app.domain.model.CalibrationSettings
import com.livewatt.app.domain.model.ClockPosition
import com.livewatt.app.domain.model.ClockScale
import com.livewatt.app.domain.model.DialTheme
import com.livewatt.app.domain.model.PolarityMode
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.domain.model.UnitMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale

private val Context.liveWattDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "livewatt_preferences"
)

class PreferencesRepository(private val context: Context) {

    private val defaultTempUnit: TempUnit =
        if (Locale.getDefault().country.equals("US", ignoreCase = true)) {
            TempUnit.FAHRENHEIT
        } else {
            TempUnit.CELSIUS
        }

    val preferences: Flow<AppPreferences> = context.liveWattDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppPreferences(
                calibration = CalibrationSettings(
                    unitMode = enumOrDefault(prefs[Keys.UNIT_MODE], UnitMode.AUTO),
                    polarityMode = enumOrDefault(prefs[Keys.POLARITY_MODE], PolarityMode.AUTO),
                    dualCellMultiplier = prefs[Keys.DUAL_CELL] ?: false,
                    smoothingEnabled = prefs[Keys.SMOOTHING] ?: true
                ),
                alarms = AlarmSettings(
                    chargeLimitEnabled = prefs[Keys.CHARGE_LIMIT_ENABLED] ?: false,
                    chargeLimitPercent = (prefs[Keys.CHARGE_LIMIT_PERCENT] ?: 80).coerceIn(50, 100),
                    tempAlarmEnabled = prefs[Keys.TEMP_ALARM_ENABLED] ?: false,
                    tempThresholdC = (prefs[Keys.TEMP_THRESHOLD_C] ?: 40.0).coerceIn(35.0, 50.0),
                    overrideSilentMode = prefs[Keys.OVERRIDE_SILENT] ?: false,
                    backgroundMonitorEnabled = prefs[Keys.BACKGROUND_MONITOR] ?: false
                ),
                selectedTheme = enumOrDefault(prefs[Keys.SELECTED_THEME], DialTheme.PURE_DIGITAL),
                accentPalette = enumOrDefault(prefs[Keys.ACCENT_PALETTE], AccentPalette.PURE_WHITE),
                tempUnit = enumOrDefault(prefs[Keys.TEMP_UNIT], defaultTempUnit),
                autoLaunchEnabled = prefs[Keys.AUTO_LAUNCH] ?: false,
                dimScreenMode = prefs[Keys.DIM_SCREEN] ?: false,
                keepScreenOnAlways = prefs[Keys.KEEP_SCREEN_ON_ALWAYS] ?: false,
                isProUnlocked = prefs[Keys.IS_PRO_UNLOCKED] ?: false,
                manualDesignCapacityMah = prefs[Keys.MANUAL_DESIGN_CAPACITY_MAH]?.takeIf { it > 0 },
                tierColorEnabled = prefs[Keys.TIER_COLOR_ENABLED] ?: true,
                clockOverlayEnabled = prefs[Keys.CLOCK_OVERLAY_ENABLED] ?: true,
                clockShowSeconds = prefs[Keys.CLOCK_SHOW_SECONDS] ?: false,
                clockPosition = enumOrDefault(prefs[Keys.CLOCK_POSITION], ClockPosition.TOP),
                clockScale = enumOrDefault(prefs[Keys.CLOCK_SCALE], ClockScale.SMALL)
            )
        }

    suspend fun setUnitMode(mode: UnitMode) {
        context.liveWattDataStore.edit { it[Keys.UNIT_MODE] = mode.name }
    }

    suspend fun setPolarityMode(mode: PolarityMode) {
        context.liveWattDataStore.edit { it[Keys.POLARITY_MODE] = mode.name }
    }

    suspend fun setDualCellMultiplier(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.DUAL_CELL] = enabled }
    }

    suspend fun setSmoothingEnabled(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.SMOOTHING] = enabled }
    }

    suspend fun setChargeLimitEnabled(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.CHARGE_LIMIT_ENABLED] = enabled }
    }

    suspend fun setChargeLimitPercent(percent: Int) {
        context.liveWattDataStore.edit { it[Keys.CHARGE_LIMIT_PERCENT] = percent.coerceIn(50, 100) }
    }

    suspend fun setTempAlarmEnabled(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.TEMP_ALARM_ENABLED] = enabled }
    }

    suspend fun setTempThresholdC(thresholdC: Double) {
        context.liveWattDataStore.edit { it[Keys.TEMP_THRESHOLD_C] = thresholdC.coerceIn(35.0, 50.0) }
    }

    suspend fun setOverrideSilentMode(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.OVERRIDE_SILENT] = enabled }
    }

    suspend fun setBackgroundMonitorEnabled(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.BACKGROUND_MONITOR] = enabled }
    }

    suspend fun setSelectedTheme(theme: DialTheme) {
        context.liveWattDataStore.edit { it[Keys.SELECTED_THEME] = theme.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.liveWattDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setTempUnit(unit: TempUnit) {
        context.liveWattDataStore.edit { it[Keys.TEMP_UNIT] = unit.name }
    }

    suspend fun setAutoLaunchEnabled(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.AUTO_LAUNCH] = enabled }
    }

    suspend fun setDimScreenMode(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.DIM_SCREEN] = enabled }
    }

    suspend fun setKeepScreenOnAlways(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.KEEP_SCREEN_ON_ALWAYS] = enabled }
    }

    suspend fun setProUnlocked(unlocked: Boolean) {
        context.liveWattDataStore.edit { it[Keys.IS_PRO_UNLOCKED] = unlocked }
    }

    suspend fun setManualDesignCapacityMah(capacityMah: Int?) {
        context.liveWattDataStore.edit {
            if (capacityMah == null || capacityMah <= 0) {
                it.remove(Keys.MANUAL_DESIGN_CAPACITY_MAH)
            } else {
                it[Keys.MANUAL_DESIGN_CAPACITY_MAH] = capacityMah.coerceIn(500, 20_000)
            }
        }
    }

    suspend fun setTierColorEnabled(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.TIER_COLOR_ENABLED] = enabled }
    }

    suspend fun setClockOverlayEnabled(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.CLOCK_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setClockShowSeconds(enabled: Boolean) {
        context.liveWattDataStore.edit { it[Keys.CLOCK_SHOW_SECONDS] = enabled }
    }

    suspend fun setClockPosition(position: ClockPosition) {
        context.liveWattDataStore.edit { it[Keys.CLOCK_POSITION] = position.name }
    }

    suspend fun setClockScale(scale: ClockScale) {
        context.liveWattDataStore.edit { it[Keys.CLOCK_SCALE] = scale.name }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw == null) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }

    private object Keys {
        val UNIT_MODE = stringPreferencesKey("unit_mode")
        val POLARITY_MODE = stringPreferencesKey("polarity_mode")
        val DUAL_CELL = booleanPreferencesKey("dual_cell")
        val SMOOTHING = booleanPreferencesKey("smoothing")
        val CHARGE_LIMIT_ENABLED = booleanPreferencesKey("charge_limit_enabled")
        val CHARGE_LIMIT_PERCENT = intPreferencesKey("charge_limit_percent")
        val TEMP_ALARM_ENABLED = booleanPreferencesKey("temp_alarm_enabled")
        val TEMP_THRESHOLD_C = doublePreferencesKey("temp_threshold_c")
        val OVERRIDE_SILENT = booleanPreferencesKey("override_silent")
        val BACKGROUND_MONITOR = booleanPreferencesKey("background_monitor")
        val SELECTED_THEME = stringPreferencesKey("selected_theme")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val AUTO_LAUNCH = booleanPreferencesKey("auto_launch")
        val DIM_SCREEN = booleanPreferencesKey("dim_screen")
        val KEEP_SCREEN_ON_ALWAYS = booleanPreferencesKey("keep_screen_on_always")
        val IS_PRO_UNLOCKED = booleanPreferencesKey("is_pro_unlocked")
        val MANUAL_DESIGN_CAPACITY_MAH = intPreferencesKey("manual_design_capacity_mah")
        val TIER_COLOR_ENABLED = booleanPreferencesKey("tier_color_enabled")
        val CLOCK_OVERLAY_ENABLED = booleanPreferencesKey("clock_overlay_enabled")
        val CLOCK_SHOW_SECONDS = booleanPreferencesKey("clock_show_seconds")
        val CLOCK_POSITION = stringPreferencesKey("clock_position")
        val CLOCK_SCALE = stringPreferencesKey("clock_scale")
    }
}

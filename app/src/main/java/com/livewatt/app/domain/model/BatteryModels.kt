package com.livewatt.app.domain.model

enum class UnitMode {
    AUTO,
    MICROAMPS,
    MILLIAMPS
}

enum class PolarityMode {
    AUTO,
    NORMAL,
    INVERTED
}

enum class PlugSource {
    NONE,
    AC,
    USB,
    WIRELESS,
    DOCK
}

enum class ChargeTier {
    IDLE,
    TRICKLE,
    STANDARD,
    FAST,
    SUPER_FAST,
    HYPER_FAST
}

enum class DialTheme(val isPro: Boolean) {
    PURE_DIGITAL(isPro = false),
    DOT_MATRIX(isPro = true),
    SEVEN_SEGMENT(isPro = true),
    ANALOG_GAUGE(isPro = true)
}

enum class AccentPalette(val isPro: Boolean, val hexColor: Long) {
    PURE_WHITE(isPro = false, hexColor = 0xFFFFFFFFL),
    SIGNAL_RED(isPro = true, hexColor = 0xFFFF3B30L),
    CYBER_AMBER(isPro = true, hexColor = 0xFFFFB020L),
    VOLT_GREEN(isPro = true, hexColor = 0xFF34C759L),
    ELECTRIC_CYAN(isPro = true, hexColor = 0xFF32D2FFL),
    ULTRA_VIOLET(isPro = true, hexColor = 0xFFA855F7L)
}

enum class TempUnit {
    CELSIUS,
    FAHRENHEIT
}

enum class BatteryHealthStatus {
    GOOD,
    OVERHEAT,
    DEAD,
    OVER_VOLTAGE,
    COLD,
    UNKNOWN
}

data class RawBatterySnapshot(
    val timestampMillis: Long = System.currentTimeMillis(),
    val currentNowRaw: Long = 0L,
    val currentAverageRaw: Long = 0L,
    val voltageMv: Int = 0,
    val temperatureTenthsC: Int = 250,
    val levelPercent: Int = 0,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val plugSource: PlugSource = PlugSource.NONE,
    val health: BatteryHealthStatus = BatteryHealthStatus.UNKNOWN
)

data class BatteryTelemetry(
    val timestampMillis: Long = 0L,
    val watts: Double = 0.0,
    val instantWatts: Double = 0.0,
    val peakSessionWatts: Double = 0.0,
    val currentMa: Double = 0.0,
    val voltageV: Double = 0.0,
    val temperatureC: Double = 25.0,
    val levelPercent: Int = 0,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val plugSource: PlugSource = PlugSource.NONE,
    val chargeTier: ChargeTier = ChargeTier.IDLE,
    val health: BatteryHealthStatus = BatteryHealthStatus.UNKNOWN,
    val detectedUnitWasMicroamps: Boolean = true,
    val polarityWasInverted: Boolean = false
)

data class CalibrationSettings(
    val unitMode: UnitMode = UnitMode.AUTO,
    val polarityMode: PolarityMode = PolarityMode.AUTO,
    val dualCellMultiplier: Boolean = false,
    val smoothingEnabled: Boolean = true
)

data class AlarmSettings(
    val chargeLimitEnabled: Boolean = false,
    val chargeLimitPercent: Int = 80,
    val tempAlarmEnabled: Boolean = false,
    val tempThresholdC: Double = 40.0,
    val overrideSilentMode: Boolean = false,
    val backgroundMonitorEnabled: Boolean = false
)

data class AppPreferences(
    val calibration: CalibrationSettings = CalibrationSettings(),
    val alarms: AlarmSettings = AlarmSettings(),
    val selectedTheme: DialTheme = DialTheme.PURE_DIGITAL,
    val accentPalette: AccentPalette = AccentPalette.PURE_WHITE,
    val tempUnit: TempUnit = TempUnit.CELSIUS,
    val autoLaunchEnabled: Boolean = false,
    val dimScreenMode: Boolean = false,
    val keepScreenOnAlways: Boolean = false,
    val isProUnlocked: Boolean = false
)

fun formatTemperature(tempC: Double, unit: TempUnit): Double = when (unit) {
    TempUnit.CELSIUS -> tempC
    TempUnit.FAHRENHEIT -> (tempC * 9.0 / 5.0) + 32.0
}

fun tempUnitSymbol(unit: TempUnit): String = when (unit) {
    TempUnit.CELSIUS -> "°C"
    TempUnit.FAHRENHEIT -> "°F"
}

package com.livewatt.app.ui.dials

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.livewatt.app.R
import com.livewatt.app.domain.model.AccentPalette
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.ChargeTier
import com.livewatt.app.domain.model.DialTheme
import com.livewatt.app.domain.model.PlugSource
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.domain.model.formatTemperature
import com.livewatt.app.domain.model.tempUnitSymbol
import com.livewatt.app.ui.theme.OledColors
import java.util.Locale
import kotlin.math.abs

/**
 * Resolves semantic charging tier coloring when enabled on the default palette (or when
 * overheating), while letting Pro custom accent palettes remain respected during normal charging.
 */
fun resolveDialAccentColor(
    telemetry: BatteryTelemetry,
    accentPalette: AccentPalette,
    isProUnlocked: Boolean,
    tierColorEnabled: Boolean
): Color {
    val effectivePalette = if (accentPalette.isPro && !isProUnlocked) {
        AccentPalette.PURE_WHITE
    } else {
        accentPalette
    }
    if (!tierColorEnabled) return Color(effectivePalette.hexColor)
    if (telemetry.temperatureC >= 40.0) return OledColors.DangerRed
    if (effectivePalette != AccentPalette.PURE_WHITE) return Color(effectivePalette.hexColor)

    return when (telemetry.chargeTier) {
        ChargeTier.IDLE, ChargeTier.TRICKLE -> Color(0xFFB0B0B0)
        ChargeTier.STANDARD, ChargeTier.FAST -> Color(0xFFFFB020)
        ChargeTier.SUPER_FAST -> Color(0xFF32D2FF)
        ChargeTier.HYPER_FAST -> Color(0xFF34C759)
    }
}

@Composable
fun DialRenderer(
    theme: DialTheme,
    telemetry: BatteryTelemetry,
    tempUnit: TempUnit,
    accentColor: Color,
    sparklineWatts: List<Float>,
    dimMode: Boolean,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val effectiveAccent = if (dimMode) accentColor.copy(alpha = 0.55f) else accentColor
    val effectiveSecondary = if (dimMode) Color(0xFF555555) else Color(0xFF8E8E8E)

    when (theme) {
        DialTheme.PURE_DIGITAL -> PureDigitalDial(
            telemetry = telemetry,
            tempUnit = tempUnit,
            accentColor = effectiveAccent,
            secondaryColor = effectiveSecondary,
            sparklineWatts = sparklineWatts,
            isLandscape = isLandscape,
            modifier = modifier
        )

        DialTheme.DOT_MATRIX -> DotMatrixDial(
            telemetry = telemetry,
            tempUnit = tempUnit,
            accentColor = effectiveAccent,
            secondaryColor = effectiveSecondary,
            isLandscape = isLandscape,
            dimMode = dimMode,
            modifier = modifier
        )

        DialTheme.SEVEN_SEGMENT -> SevenSegmentDial(
            telemetry = telemetry,
            tempUnit = tempUnit,
            accentColor = effectiveAccent,
            secondaryColor = effectiveSecondary,
            isLandscape = isLandscape,
            dimMode = dimMode,
            modifier = modifier
        )

        DialTheme.ANALOG_GAUGE -> AnalogGaugeDial(
            telemetry = telemetry,
            tempUnit = tempUnit,
            accentColor = effectiveAccent,
            secondaryColor = effectiveSecondary,
            isLandscape = isLandscape,
            dimMode = dimMode,
            modifier = modifier
        )
    }
}

@Composable
fun chargeTierLabel(tier: ChargeTier): String = when (tier) {
    ChargeTier.IDLE -> stringResource(R.string.tier_idle)
    ChargeTier.TRICKLE -> stringResource(R.string.tier_trickle)
    ChargeTier.STANDARD -> stringResource(R.string.tier_standard)
    ChargeTier.FAST -> stringResource(R.string.tier_fast)
    ChargeTier.SUPER_FAST -> stringResource(R.string.tier_super_fast)
    ChargeTier.HYPER_FAST -> stringResource(R.string.tier_hyper_fast)
}

@Composable
fun plugSourceLabel(source: PlugSource): String = when (source) {
    PlugSource.NONE -> stringResource(R.string.plug_battery)
    PlugSource.AC -> stringResource(R.string.plug_ac)
    PlugSource.USB -> stringResource(R.string.plug_usb)
    PlugSource.WIRELESS -> stringResource(R.string.plug_wireless)
    PlugSource.DOCK -> stringResource(R.string.plug_dock)
}

fun formatWattNumber(telemetry: BatteryTelemetry): String =
    String.format(Locale.US, "%.1f", abs(telemetry.watts))

fun formatTempText(tempC: Double, tempUnit: TempUnit): String =
    String.format(Locale.US, "%.1f%s", formatTemperature(tempC, tempUnit), tempUnitSymbol(tempUnit))

fun formatCurrentText(currentMa: Double): String =
    String.format(Locale.US, "%.0f mA", currentMa)

fun formatVoltageText(voltageV: Double): String =
    String.format(Locale.US, "%.2f V", voltageV)

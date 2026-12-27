package com.livewatt.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.livewatt.app.AppContainer
import com.livewatt.app.BuildConfig
import com.livewatt.app.R
import com.livewatt.app.debug.DebugSimulatorSection
import com.livewatt.app.domain.model.AppPreferences
import com.livewatt.app.domain.model.ClockPosition
import com.livewatt.app.domain.model.ClockScale
import com.livewatt.app.domain.model.PolarityMode
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.domain.model.UnitMode
import com.livewatt.app.ui.theme.OledColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    preferences: AppPreferences,
    accentColor: Color,
    onSetUnitMode: (UnitMode) -> Unit,
    onSetPolarityMode: (PolarityMode) -> Unit,
    onSetDualCell: (Boolean) -> Unit,
    onSetSmoothing: (Boolean) -> Unit,
    onSetTempUnit: (TempUnit) -> Unit,
    onSetAutoLaunch: (Boolean) -> Unit,
    onSetDimMode: (Boolean) -> Unit,
    onSetKeepScreenOnAlways: (Boolean) -> Unit,
    onSetTierColorEnabled: (Boolean) -> Unit,
    onSetClockOverlayEnabled: (Boolean) -> Unit,
    onSetClockShowSeconds: (Boolean) -> Unit,
    onSetClockPosition: (ClockPosition) -> Unit,
    onSetClockScale: (ClockScale) -> Unit,
    onRestorePurchases: () -> Unit,
    onOpenPaywall: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val hasOverlayPermission = Settings.canDrawOverlays(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledColors.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = OledColors.TextPrimary
                )
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = OledColors.TextPrimary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pro status banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OledColors.SurfaceCard,
                border = BorderStroke(1.dp, if (preferences.isProUnlocked) OledColors.OkGreen.copy(alpha = 0.5f) else accentColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (preferences.isProUnlocked) stringResource(R.string.pro_active_title) else stringResource(R.string.pro_banner_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (preferences.isProUnlocked) OledColors.OkGreen else OledColors.TextPrimary
                        )
                        Text(
                            text = if (preferences.isProUnlocked) stringResource(R.string.pro_active_desc) else stringResource(R.string.pro_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = OledColors.TextSecondary
                        )
                    }
                    if (!preferences.isProUnlocked) {
                        Button(
                            onClick = onOpenPaywall,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(stringResource(R.string.pro_upgrade_short))
                        }
                    }
                }
            }

            // Automatic display setup (Screensaver + optional instant popup)
            SettingsCard(title = stringResource(R.string.section_auto_display)) {
                Text(
                    text = stringResource(R.string.screensaver_guide_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = OledColors.TextSecondary
                )
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(R.string.action_open_screensaver_settings))
                }
                Spacer(modifier = Modifier.height(4.dp))
                SwitchSettingRow(
                    title = stringResource(R.string.auto_launch_title),
                    subtitle = if (hasOverlayPermission) {
                        stringResource(R.string.auto_launch_desc_ready)
                    } else {
                        stringResource(R.string.auto_launch_desc_permission)
                    },
                    checked = preferences.autoLaunchEnabled && hasOverlayPermission,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasOverlayPermission) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            runCatching { context.startActivity(intent) }
                        } else {
                            onSetAutoLaunch(enabled)
                        }
                    }
                )
            }

            // Display preferences
            SettingsCard(title = stringResource(R.string.section_display)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.temp_unit_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = OledColors.TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TempUnit.entries.forEach { unit ->
                            SelectableChip(
                                label = if (unit == TempUnit.CELSIUS) "°C" else "°F",
                                selected = preferences.tempUnit == unit,
                                accentColor = accentColor,
                                onClick = { onSetTempUnit(unit) }
                            )
                        }
                    }
                }
                SwitchSettingRow(
                    title = stringResource(R.string.dim_mode_title),
                    subtitle = stringResource(R.string.dim_mode_desc),
                    checked = preferences.dimScreenMode,
                    onCheckedChange = onSetDimMode
                )
                SwitchSettingRow(
                    title = stringResource(R.string.keep_screen_on_title),
                    subtitle = stringResource(R.string.keep_screen_on_desc),
                    checked = preferences.keepScreenOnAlways,
                    onCheckedChange = onSetKeepScreenOnAlways
                )
                SwitchSettingRow(
                    title = stringResource(R.string.tier_color_title),
                    subtitle = stringResource(R.string.tier_color_desc),
                    checked = preferences.tierColorEnabled,
                    onCheckedChange = onSetTierColorEnabled
                )
                SwitchSettingRow(
                    title = stringResource(R.string.clock_overlay_title),
                    subtitle = stringResource(R.string.clock_overlay_desc),
                    checked = preferences.clockOverlayEnabled,
                    onCheckedChange = onSetClockOverlayEnabled
                )
                if (preferences.clockOverlayEnabled) {
                    val isPro = preferences.isProUnlocked
                    SwitchSettingRow(
                        title = stringResource(R.string.clock_seconds_title) + if (isPro) "" else " (PRO)",
                        subtitle = stringResource(R.string.clock_seconds_desc),
                        checked = preferences.clockShowSeconds && isPro,
                        onCheckedChange = { enabled ->
                            if (isPro) onSetClockShowSeconds(enabled) else onOpenPaywall()
                        }
                    )
                    Text(
                        text = stringResource(R.string.clock_position_label) + if (isPro) "" else " (PRO)",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledColors.TextSecondary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClockPosition.entries.forEach { pos ->
                            SelectableChip(
                                label = when (pos) {
                                    ClockPosition.TOP -> stringResource(R.string.clock_pos_top)
                                    ClockPosition.BOTTOM -> stringResource(R.string.clock_pos_bottom)
                                },
                                selected = preferences.clockPosition == pos && (isPro || pos == ClockPosition.TOP),
                                accentColor = accentColor,
                                onClick = { if (isPro) onSetClockPosition(pos) else onOpenPaywall() }
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.clock_scale_label) + if (isPro) "" else " (PRO)",
                        style = MaterialTheme.typography.labelSmall,
                        color = OledColors.TextSecondary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClockScale.entries.forEach { scale ->
                            SelectableChip(
                                label = when (scale) {
                                    ClockScale.SMALL -> stringResource(R.string.clock_scale_small)
                                    ClockScale.MEDIUM -> stringResource(R.string.clock_scale_medium)
                                    ClockScale.LARGE -> stringResource(R.string.clock_scale_large)
                                },
                                selected = preferences.clockScale == scale && (isPro || scale == ClockScale.SMALL),
                                accentColor = accentColor,
                                onClick = { if (isPro) onSetClockScale(scale) else onOpenPaywall() }
                            )
                        }
                    }
                }
            }

            // Hardware calibration
            SettingsCard(title = stringResource(R.string.section_calibration)) {
                Text(
                    text = stringResource(R.string.calibration_explainer),
                    style = MaterialTheme.typography.bodySmall,
                    color = OledColors.TextSecondary
                )
                SwitchSettingRow(
                    title = stringResource(R.string.dual_cell_title),
                    subtitle = stringResource(R.string.dual_cell_desc),
                    checked = preferences.calibration.dualCellMultiplier,
                    onCheckedChange = onSetDualCell
                )
                SwitchSettingRow(
                    title = stringResource(R.string.smoothing_title),
                    subtitle = stringResource(R.string.smoothing_desc),
                    checked = preferences.calibration.smoothingEnabled,
                    onCheckedChange = onSetSmoothing
                )

                Text(
                    text = stringResource(R.string.unit_mode_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = OledColors.TextSecondary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnitMode.entries.forEach { mode ->
                        SelectableChip(
                            label = when (mode) {
                                UnitMode.AUTO -> stringResource(R.string.mode_auto)
                                UnitMode.MICROAMPS -> "µA"
                                UnitMode.MILLIAMPS -> "mA"
                            },
                            selected = preferences.calibration.unitMode == mode,
                            accentColor = accentColor,
                            onClick = { onSetUnitMode(mode) }
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.polarity_mode_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = OledColors.TextSecondary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PolarityMode.entries.forEach { mode ->
                        SelectableChip(
                            label = when (mode) {
                                PolarityMode.AUTO -> stringResource(R.string.mode_auto)
                                PolarityMode.NORMAL -> stringResource(R.string.mode_normal)
                                PolarityMode.INVERTED -> stringResource(R.string.mode_inverted)
                            },
                            selected = preferences.calibration.polarityMode == mode,
                            accentColor = accentColor,
                            onClick = { onSetPolarityMode(mode) }
                        )
                    }
                }
            }

            // Privacy pledge & billing restore
            SettingsCard(title = stringResource(R.string.section_privacy)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = OledColors.OkGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.privacy_pledge_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = OledColors.TextPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.privacy_pledge_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = OledColors.TextSecondary
                )
                OutlinedButton(
                    onClick = onRestorePurchases,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(stringResource(R.string.action_restore_purchases))
                }
                Text(
                    text = "LiveWatt v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OledColors.TextMuted
                )
            }

            // Compiled strictly into debug builds; no-op in release
            DebugSimulatorSection(container = container)
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = OledColors.SurfaceCard,
        border = BorderStroke(1.dp, OledColors.BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = OledColors.TextSecondary
            )
            content()
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accentColor.copy(alpha = 0.2f),
            selectedLabelColor = accentColor,
            labelColor = OledColors.TextSecondary
        )
    )
}

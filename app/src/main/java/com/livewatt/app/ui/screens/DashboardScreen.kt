package com.livewatt.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.livewatt.app.R
import com.livewatt.app.domain.AlarmEvent
import com.livewatt.app.domain.ChargeEtaCalculator
import com.livewatt.app.domain.model.AccentPalette
import com.livewatt.app.domain.model.ActiveSessionStats
import com.livewatt.app.domain.model.AppPreferences
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.ClockPosition
import com.livewatt.app.domain.model.ClockScale
import com.livewatt.app.domain.model.DialTheme
import com.livewatt.app.ui.components.ClockOverlay
import com.livewatt.app.ui.components.oledBurnInShift
import com.livewatt.app.ui.dials.DialRenderer
import com.livewatt.app.ui.dials.resolveDialAccentColor
import com.livewatt.app.ui.theme.OledColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    telemetry: BatteryTelemetry,
    preferences: AppPreferences,
    sparklineWatts: List<Float>,
    activeSessionStats: ActiveSessionStats,
    effectiveCapacityMah: Double?,
    activeAlert: AlarmEvent,
    immersiveMode: Boolean,
    onToggleImmersive: () -> Unit,
    onSelectTheme: (DialTheme) -> Unit,
    onSelectAccent: (AccentPalette) -> Unit,
    onOpenHealth: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPaywall: () -> Unit,
    onDismissAlert: () -> Unit
) {
    var showThemeSheet by remember { mutableStateOf(false) }

    val effectiveTheme = if (preferences.selectedTheme.isPro && !preferences.isProUnlocked) {
        DialTheme.PURE_DIGITAL
    } else {
        preferences.selectedTheme
    }
    val accentColor = resolveDialAccentColor(
        telemetry = telemetry,
        accentPalette = preferences.accentPalette,
        isProUnlocked = preferences.isProUnlocked,
        tierColorEnabled = preferences.tierColorEnabled
    )

    // Subtle one-shot pulse animation whenever charger transitions from unplugged to plugged in
    val pulseScale = remember { Animatable(1f) }
    var prevCharging by remember { mutableStateOf(telemetry.isCharging) }
    LaunchedEffect(telemetry.isCharging) {
        if (!prevCharging && telemetry.isCharging) {
            pulseScale.snapTo(0.96f)
            pulseScale.animateTo(1.03f, animationSpec = tween(220))
            pulseScale.animateTo(1f, animationSpec = tween(320))
        }
        prevCharging = telemetry.isCharging
    }

    val etaToFull = ChargeEtaCalculator.estimateMinutesToTarget(telemetry, 100, effectiveCapacityMah)
    val customTarget = preferences.alarms.chargeLimitPercent.coerceIn(50, 99)
    val etaToCustom = if (preferences.isProUnlocked) {
        ChargeEtaCalculator.estimateMinutesToTarget(telemetry, customTarget, effectiveCapacityMah)
    } else {
        null
    }

    val clockPosition = if (preferences.isProUnlocked) preferences.clockPosition else ClockPosition.TOP
    val clockScale = if (preferences.isProUnlocked) preferences.clockScale else ClockScale.SMALL
    val clockShowSeconds = preferences.isProUnlocked && preferences.clockShowSeconds

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleImmersive
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = if (immersiveMode) 0.dp else 72.dp)
                .oledBurnInShift(enabled = telemetry.isCharging || immersiveMode)
                .graphicsLayer {
                    scaleX = pulseScale.value
                    scaleY = pulseScale.value
                }
        ) {
            DialRenderer(
                theme = effectiveTheme,
                telemetry = telemetry,
                tempUnit = preferences.tempUnit,
                accentColor = accentColor,
                sparklineWatts = sparklineWatts,
                dimMode = preferences.dimScreenMode
            )

            if (preferences.clockOverlayEnabled) {
                ClockOverlay(
                    showSeconds = clockShowSeconds,
                    scale = clockScale,
                    color = if (preferences.dimScreenMode) Color(0xFF5A5A5A) else Color(0xFF9A9A9A),
                    modifier = Modifier
                        .align(
                            if (clockPosition == ClockPosition.TOP) Alignment.TopCenter else Alignment.BottomCenter
                        )
                        .padding(
                            top = if (clockPosition == ClockPosition.TOP) 10.dp else 0.dp,
                            bottom = if (clockPosition == ClockPosition.BOTTOM) 18.dp else 0.dp
                        )
                )
            }

            if (telemetry.isCharging && !immersiveMode && (etaToFull != null || activeSessionStats.chargedMah >= 1.0)) {
                val parts = buildList {
                    if (etaToCustom != null) add("→${customTarget}% ${ChargeEtaCalculator.formatMinutes(etaToCustom)}")
                    if (etaToFull != null) add("→100% ${ChargeEtaCalculator.formatMinutes(etaToFull)}")
                    if (activeSessionStats.chargedMah >= 1.0) {
                        add(String.format(Locale.US, "+%.0f mAh", activeSessionStats.chargedMah))
                    }
                }
                if (parts.isNotEmpty()) {
                    Text(
                        text = parts.joinToString("  ·  "),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (preferences.dimScreenMode) Color(0xFF555555) else Color(0xFF8A8A8A),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp)
                    )
                }
            }
        }

        // Active alarm banner floating cleanly over the top
        AnimatedVisibility(
            visible = activeAlert != AlarmEvent.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = OledColors.DangerRed,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (activeAlert == AlarmEvent.HIGH_TEMPERATURE) {
                            stringResource(R.string.banner_high_temp)
                        } else {
                            stringResource(R.string.banner_charge_limit, telemetry.levelPercent)
                        },
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onDismissAlert,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Black,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.VolumeOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_dismiss))
                    }
                }
            }
        }

        // Minimalist bottom control bar hidden automatically in immersive photo/nightstand mode
        AnimatedVisibility(
            visible = !immersiveMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = OledColors.SurfaceCard,
                border = BorderStroke(1.dp, OledColors.BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavBarItem(
                        icon = Icons.Outlined.Palette,
                        label = stringResource(R.string.nav_themes),
                        onClick = { showThemeSheet = true }
                    )
                    NavBarItem(
                        icon = Icons.Outlined.BatteryChargingFull,
                        label = stringResource(R.string.nav_health),
                        onClick = onOpenHealth
                    )
                    NavBarItem(
                        icon = Icons.Outlined.History,
                        label = stringResource(R.string.nav_history),
                        onClick = onOpenHistory
                    )
                    NavBarItem(
                        icon = Icons.Outlined.Alarm,
                        label = stringResource(R.string.nav_alarms),
                        onClick = onOpenAlarms
                    )
                    NavBarItem(
                        icon = Icons.Outlined.Settings,
                        label = stringResource(R.string.nav_settings),
                        onClick = onOpenSettings
                    )
                }
            }
        }
    }

    if (showThemeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = OledColors.SurfaceCard,
            contentColor = OledColors.TextPrimary
        ) {
            ThemePickerSheetContent(
                selectedTheme = preferences.selectedTheme,
                selectedAccent = preferences.accentPalette,
                isProUnlocked = preferences.isProUnlocked,
                onSelectTheme = { theme ->
                    if (theme.isPro && !preferences.isProUnlocked) {
                        showThemeSheet = false
                        onOpenPaywall()
                    } else {
                        onSelectTheme(theme)
                    }
                },
                onSelectAccent = { palette ->
                    if (palette.isPro && !preferences.isProUnlocked) {
                        showThemeSheet = false
                        onOpenPaywall()
                    } else {
                        onSelectAccent(palette)
                    }
                }
            )
        }
    }
}

@Composable
private fun NavBarItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = OledColors.TextPrimary,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OledColors.TextSecondary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemePickerSheetContent(
    selectedTheme: DialTheme,
    selectedAccent: AccentPalette,
    isProUnlocked: Boolean,
    onSelectTheme: (DialTheme) -> Unit,
    onSelectAccent: (AccentPalette) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.themes_title),
            style = MaterialTheme.typography.headlineSmall,
            color = OledColors.TextPrimary
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DialTheme.entries.forEach { theme ->
                val locked = theme.isPro && !isProUnlocked
                val isSelected = selectedTheme == theme
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) Color(0xFF1A1A1A) else OledColors.PureBlack,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) Color(selectedAccent.hexColor) else OledColors.BorderHairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectTheme(theme) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = when (theme) {
                                    DialTheme.PURE_DIGITAL -> stringResource(R.string.theme_pure_digital)
                                    DialTheme.DOT_MATRIX -> stringResource(R.string.theme_dot_matrix)
                                    DialTheme.SEVEN_SEGMENT -> stringResource(R.string.theme_seven_segment)
                                    DialTheme.ANALOG_GAUGE -> stringResource(R.string.theme_analog_gauge)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = OledColors.TextPrimary
                            )
                            Text(
                                text = when (theme) {
                                    DialTheme.PURE_DIGITAL -> stringResource(R.string.theme_pure_digital_desc)
                                    DialTheme.DOT_MATRIX -> stringResource(R.string.theme_dot_matrix_desc)
                                    DialTheme.SEVEN_SEGMENT -> stringResource(R.string.theme_seven_segment_desc)
                                    DialTheme.ANALOG_GAUGE -> stringResource(R.string.theme_analog_gauge_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = OledColors.TextSecondary
                            )
                        }
                        if (locked) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF261E0A)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = OledColors.WarningAmber,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "PRO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OledColors.WarningAmber
                                    )
                                }
                            }
                        } else if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(selectedAccent.hexColor))
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.accent_title),
            style = MaterialTheme.typography.labelMedium,
            color = OledColors.TextSecondary
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            AccentPalette.entries.forEach { palette ->
                val locked = palette.isPro && !isProUnlocked
                val isSelected = selectedAccent == palette
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) Color.White else OledColors.BorderHairline,
                            shape = CircleShape
                        )
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(Color(palette.hexColor))
                        .clickable { onSelectAccent(palette) }
                ) {
                    if (locked) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "PRO",
                            tint = Color.Black.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

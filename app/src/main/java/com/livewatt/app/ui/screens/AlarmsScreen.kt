package com.livewatt.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.livewatt.app.R
import com.livewatt.app.domain.model.AppPreferences
import com.livewatt.app.domain.model.formatTemperature
import com.livewatt.app.domain.model.tempUnitSymbol
import com.livewatt.app.ui.theme.OledColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AlarmsScreen(
    preferences: AppPreferences,
    accentColor: Color,
    onSetChargeLimitEnabled: (Boolean) -> Unit,
    onSetChargeLimitPercent: (Int) -> Unit,
    onSetTempAlarmEnabled: (Boolean) -> Unit,
    onSetTempThresholdC: (Double) -> Unit,
    onSetOverrideSilent: (Boolean) -> Unit,
    onSetBackgroundMonitor: (Boolean) -> Unit,
    onTestAlarm: () -> Unit,
    onOpenPaywall: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val isPro = preferences.isProUnlocked
    val alarms = preferences.alarms

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Service degrades gracefully if denied */ }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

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
                text = stringResource(R.string.alarms_title),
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
            // Charge limit card (Pro)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OledColors.SurfaceCard,
                border = BorderStroke(1.dp, OledColors.BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.alarm_charge_limit_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OledColors.TextPrimary
                                )
                                if (!isPro) ProBadge()
                            }
                            Text(
                                text = stringResource(R.string.alarm_charge_limit_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = OledColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = alarms.chargeLimitEnabled && isPro,
                            onCheckedChange = { enabled ->
                                if (!isPro) onOpenPaywall()
                                else {
                                    if (enabled) ensureNotificationPermission()
                                    onSetChargeLimitEnabled(enabled)
                                }
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.alarm_target_level),
                            style = MaterialTheme.typography.labelSmall,
                            color = OledColors.TextSecondary
                        )
                        Text(
                            text = "${alarms.chargeLimitPercent}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                            color = accentColor
                        )
                    }
                    Slider(
                        value = alarms.chargeLimitPercent.toFloat(),
                        onValueChange = { if (isPro) onSetChargeLimitPercent(it.roundToInt()) else onOpenPaywall() },
                        valueRange = 50f..100f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor
                        )
                    )
                }
            }

            // High temperature card (Pro)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OledColors.SurfaceCard,
                border = BorderStroke(1.dp, OledColors.BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.alarm_temp_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OledColors.TextPrimary
                                )
                                if (!isPro) ProBadge()
                            }
                            Text(
                                text = stringResource(R.string.alarm_temp_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = OledColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = alarms.tempAlarmEnabled && isPro,
                            onCheckedChange = { enabled ->
                                if (!isPro) onOpenPaywall()
                                else {
                                    if (enabled) ensureNotificationPermission()
                                    onSetTempAlarmEnabled(enabled)
                                }
                            }
                        )
                    }

                    val displayThreshold = String.format(
                        Locale.US,
                        "%.0f%s",
                        formatTemperature(alarms.tempThresholdC, preferences.tempUnit),
                        tempUnitSymbol(preferences.tempUnit)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.alarm_threshold_temp),
                            style = MaterialTheme.typography.labelSmall,
                            color = OledColors.TextSecondary
                        )
                        Text(
                            text = displayThreshold,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                            color = OledColors.DangerRed
                        )
                    }
                    Slider(
                        value = alarms.tempThresholdC.toFloat(),
                        onValueChange = { if (isPro) onSetTempThresholdC(it.roundToInt().toDouble()) else onOpenPaywall() },
                        valueRange = 35f..50f,
                        steps = 14,
                        colors = SliderDefaults.colors(
                            thumbColor = OledColors.DangerRed,
                            activeTrackColor = OledColors.DangerRed
                        )
                    )
                }
            }

            // Background monitoring + silent override
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OledColors.SurfaceCard,
                border = BorderStroke(1.dp, OledColors.BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SwitchSettingRow(
                        title = stringResource(R.string.alarm_bg_monitor_title),
                        subtitle = stringResource(R.string.alarm_bg_monitor_desc),
                        checked = alarms.backgroundMonitorEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) ensureNotificationPermission()
                            onSetBackgroundMonitor(enabled)
                        }
                    )
                    SwitchSettingRow(
                        title = stringResource(R.string.alarm_override_silent_title),
                        subtitle = stringResource(R.string.alarm_override_silent_desc),
                        checked = alarms.overrideSilentMode,
                        onCheckedChange = onSetOverrideSilent
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    ensureNotificationPermission()
                    onTestAlarm()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor)
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.alarm_test_button))
            }

            if (!isPro) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onOpenPaywall,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.pro_unlock_cta))
                }
            }
        }
    }
}

@Composable
private fun ProBadge() {
    Spacer(modifier = Modifier.width(8.dp))
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFF261E0A)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = OledColors.WarningAmber,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "PRO",
                style = MaterialTheme.typography.labelSmall,
                color = OledColors.WarningAmber
            )
        }
    }
}

@Composable
fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = OledColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = OledColors.TextSecondary
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

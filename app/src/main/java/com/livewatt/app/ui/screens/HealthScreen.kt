package com.livewatt.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.livewatt.app.R
import com.livewatt.app.data.db.BatteryHealthSampleEntity
import com.livewatt.app.domain.ChargeEtaCalculator
import com.livewatt.app.domain.model.ActiveSessionStats
import com.livewatt.app.domain.model.AppPreferences
import com.livewatt.app.domain.model.BatteryHealthStatus
import com.livewatt.app.domain.model.BatteryHealthSummary
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.DesignCapacityInfo
import com.livewatt.app.domain.model.DesignCapacitySource
import com.livewatt.app.domain.model.HealthConfidence
import com.livewatt.app.domain.model.formatTemperature
import com.livewatt.app.domain.model.tempUnitSymbol
import com.livewatt.app.ui.theme.OledColors
import kotlinx.coroutines.flow.Flow
import java.util.Locale

@Composable
fun HealthScreen(
    telemetry: BatteryTelemetry,
    preferences: AppPreferences,
    designCapacityInfo: DesignCapacityInfo,
    healthSummary: BatteryHealthSummary,
    healthSamplesFlow: Flow<List<BatteryHealthSampleEntity>>,
    activeSessionStats: ActiveSessionStats,
    accentColor: Color,
    onSetManualDesignCapacity: (Int?) -> Unit,
    onOpenPaywall: () -> Unit,
    onBack: () -> Unit
) {
    val isPro = preferences.isProUnlocked
    val healthSamples by healthSamplesFlow.collectAsState(initial = emptyList())
    val effectiveCapacity = healthSummary.estimatedCapacityMah ?: designCapacityInfo.capacityMah

    val etaToFull = ChargeEtaCalculator.estimateMinutesToTarget(telemetry, 100, effectiveCapacity)
    val customTarget = preferences.alarms.chargeLimitPercent.coerceIn(50, 99)
    val etaToTarget = ChargeEtaCalculator.estimateMinutesToTarget(telemetry, customTarget, effectiveCapacity)

    var showCapacityDialog by remember { mutableStateOf(false) }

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
                text = stringResource(R.string.health_title),
                style = MaterialTheme.typography.headlineSmall,
                color = OledColors.TextPrimary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Free: Native Android battery status & design capacity
            item {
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
                            text = stringResource(R.string.health_section_native).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = OledColors.TextSecondary
                        )

                        HealthKeyValueRow(
                            label = stringResource(R.string.health_status_label),
                            value = batteryHealthLabel(telemetry.health),
                            valueColor = when (telemetry.health) {
                                BatteryHealthStatus.GOOD -> OledColors.OkGreen
                                BatteryHealthStatus.OVERHEAT,
                                BatteryHealthStatus.OVER_VOLTAGE,
                                BatteryHealthStatus.DEAD -> OledColors.DangerRed
                                BatteryHealthStatus.COLD -> Color(0xFF32D2FF)
                                BatteryHealthStatus.UNKNOWN -> OledColors.TextSecondary
                            }
                        )

                        HealthKeyValueRow(
                            label = stringResource(R.string.health_cycles_label),
                            value = telemetry.cycleCount?.toString()
                                ?: stringResource(R.string.health_not_reported),
                            valueColor = if (telemetry.cycleCount != null) OledColors.TextPrimary else OledColors.TextMuted
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.health_design_capacity_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OledColors.TextSecondary
                                )
                                Text(
                                    text = when (designCapacityInfo.source) {
                                        DesignCapacitySource.MANUAL -> stringResource(R.string.health_source_manual)
                                        DesignCapacitySource.POWER_PROFILE -> stringResource(R.string.health_source_system)
                                        DesignCapacitySource.UNAVAILABLE -> stringResource(R.string.health_source_unset)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OledColors.TextMuted
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = designCapacityInfo.capacityMah?.let {
                                        String.format(Locale.US, "%.0f mAh", it)
                                    } ?: stringResource(R.string.health_tap_to_set),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                    color = accentColor
                                )
                                IconButton(
                                    onClick = { showCapacityDialog = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.health_edit_capacity),
                                        tint = OledColors.TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        HealthKeyValueRow(
                            label = stringResource(R.string.health_charge_counter_label),
                            value = telemetry.chargeCounterUah?.let {
                                String.format(Locale.US, "%.0f mAh", it / 1000.0)
                            } ?: stringResource(R.string.health_not_reported),
                            valueColor = if (telemetry.chargeCounterUah != null) OledColors.TextPrimary else OledColors.TextMuted
                        )

                        HealthKeyValueRow(
                            label = stringResource(R.string.health_eta_full_label),
                            value = etaToFull?.let { ChargeEtaCalculator.formatMinutes(it) }
                                ?: if (telemetry.isFull) stringResource(R.string.status_full) else "—",
                            valueColor = accentColor
                        )
                    }
                }
            }

            // Free: Active charging session efficiency summary
            item {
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
                            text = stringResource(R.string.health_section_session).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = OledColors.TextSecondary
                        )
                        if (!activeSessionStats.isActive) {
                            Text(
                                text = stringResource(R.string.health_session_idle),
                                style = MaterialTheme.typography.bodySmall,
                                color = OledColors.TextMuted
                            )
                        } else {
                            val durationMin = (activeSessionStats.durationMillis / 60_000L).toInt()
                            val durationSec = ((activeSessionStats.durationMillis % 60_000L) / 1000L).toInt()
                            val peakTemp = formatTemperature(activeSessionStats.peakTempC, preferences.tempUnit)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatMini(
                                    label = stringResource(R.string.health_stat_charged_mah),
                                    value = String.format(Locale.US, "+%.0f mAh", activeSessionStats.chargedMah),
                                    color = accentColor
                                )
                                StatMini(
                                    label = stringResource(R.string.health_stat_elapsed),
                                    value = String.format(Locale.US, "%02d:%02d", durationMin, durationSec),
                                    color = OledColors.TextPrimary
                                )
                                StatMini(
                                    label = stringResource(R.string.health_stat_avg_w),
                                    value = String.format(Locale.US, "%.1f W", activeSessionStats.avgWatts),
                                    color = OledColors.TextPrimary
                                )
                                StatMini(
                                    label = stringResource(R.string.health_stat_peak_temp),
                                    value = String.format(Locale.US, "%.1f%s", peakTemp, tempUnitSymbol(preferences.tempUnit)),
                                    color = if (activeSessionStats.peakTempC >= 40.0) OledColors.DangerRed else OledColors.TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Pro: Estimated real capacity, health %, custom target ETA, and long-term trend chart
            item {
                val previewPoints = remember { listOf(96.4, 95.8, 95.1, 94.3, 93.7, 93.2) }
                val chartValues = if (isPro) {
                    healthSamples.reversed().mapNotNull { it.healthPercent }
                } else {
                    previewPoints
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OledColors.SurfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (isPro) OledColors.BorderHairline else OledColors.WarningAmber.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.health_section_estimate).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OledColors.TextSecondary
                                )
                                if (!isPro) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFF261E0A)) {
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
                            }
                            if (isPro) {
                                Text(
                                    text = confidenceLabel(healthSummary.confidence, healthSummary.sampleCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OledColors.TextMuted
                                )
                            }
                        }

                        if (isPro) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text(
                                        text = healthSummary.healthPercent?.let {
                                            String.format(Locale.US, "%.1f%%", it)
                                        } ?: "—",
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontWeight = FontWeight.Light,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = when {
                                            healthSummary.healthPercent == null -> OledColors.TextMuted
                                            healthSummary.healthPercent >= 85.0 -> OledColors.OkGreen
                                            healthSummary.healthPercent >= 75.0 -> OledColors.WarningAmber
                                            else -> OledColors.DangerRed
                                        }
                                    )
                                    Text(
                                        text = healthSummary.estimatedCapacityMah?.let {
                                            stringResource(R.string.health_estimated_cap_value, it)
                                        } ?: stringResource(R.string.health_need_more_sessions),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OledColors.TextSecondary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = stringResource(R.string.health_eta_target_label, customTarget),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OledColors.TextSecondary
                                    )
                                    Text(
                                        text = etaToTarget?.let { ChargeEtaCalculator.formatMinutes(it) } ?: "—",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = accentColor
                                    )
                                }
                            }
                        }

                        HealthTrendChart(
                            values = chartValues,
                            accentColor = accentColor,
                            isLocked = !isPro,
                            onUnlockClick = onOpenPaywall
                        )

                        Text(
                            text = stringResource(R.string.health_estimate_disclaimer),
                            style = MaterialTheme.typography.bodySmall,
                            color = OledColors.TextMuted
                        )

                        if (!isPro) {
                            Button(
                                onClick = onOpenPaywall,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(stringResource(R.string.pro_unlock_cta))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCapacityDialog) {
        var input by remember {
            mutableStateOf(preferences.manualDesignCapacityMah?.toString() ?: designCapacityInfo.capacityMah?.toInt()?.toString() ?: "")
        }
        AlertDialog(
            onDismissRequest = { showCapacityDialog = false },
            containerColor = OledColors.SurfaceCard,
            titleContentColor = OledColors.TextPrimary,
            textContentColor = OledColors.TextSecondary,
            title = { Text(stringResource(R.string.health_edit_capacity)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.health_edit_capacity_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { raw -> input = raw.filter { it.isDigit() }.take(5) },
                        singleLine = true,
                        label = { Text("mAh") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = input.toIntOrNull()?.takeIf { it in 500..20_000 }
                        if (parsed != null) {
                            onSetManualDesignCapacity(parsed)
                        }
                        showCapacityDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_save), color = accentColor)
                }
            },
            dismissButton = {
                Row {
                    if (preferences.manualDesignCapacityMah != null) {
                        TextButton(
                            onClick = {
                                onSetManualDesignCapacity(null)
                                showCapacityDialog = false
                            }
                        ) {
                            Text(stringResource(R.string.action_auto), color = OledColors.TextSecondary)
                        }
                    }
                    TextButton(onClick = { showCapacityDialog = false }) {
                        Text(stringResource(R.string.action_cancel), color = OledColors.TextSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun HealthKeyValueRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = OledColors.TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
            color = valueColor
        )
    }
}

@Composable
private fun StatMini(label: String, value: String, color: Color) {
    Column {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = OledColors.TextMuted
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
            color = color
        )
    }
}

@Composable
private fun HealthTrendChart(
    values: List<Double>,
    accentColor: Color,
    isLocked: Boolean,
    onUnlockClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        if (values.size < 2) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF0A0A0A), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.health_trend_waiting),
                    style = MaterialTheme.typography.bodySmall,
                    color = OledColors.TextMuted
                )
            }
        } else {
            Canvas(modifier = Modifier.matchParentSize()) {
                val minV = (values.minOrNull() ?: 70.0) - 2.0
                val maxV = (values.maxOrNull() ?: 100.0) + 2.0
                val span = (maxV - minV).coerceAtLeast(4.0)
                val stepX = size.width / (values.size - 1).coerceAtLeast(1)

                for (i in 0..2) {
                    val y = size.height * (i / 2f)
                    drawLine(
                        color = Color(0xFF1A1A1A),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                }

                val line = Path()
                val fill = Path()
                values.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = size.height - (((v - minV) / span).toFloat() * size.height * 0.85f) - 8f
                    if (idx == 0) {
                        line.moveTo(x, y)
                        fill.moveTo(x, size.height)
                        fill.lineTo(x, y)
                    } else {
                        line.lineTo(x, y)
                        fill.lineTo(x, y)
                    }
                    drawCircle(color = accentColor, radius = 5f, center = Offset(x, y))
                }
                fill.lineTo(size.width, size.height)
                fill.close()

                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        listOf(accentColor.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
                drawPath(
                    path = line,
                    color = accentColor,
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        if (isLocked) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onUnlockClick),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF1A1407),
                    border = BorderStroke(1.dp, OledColors.WarningAmber.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = OledColors.WarningAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "PRO · ${stringResource(R.string.health_trend_preview)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = OledColors.WarningAmber
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun batteryHealthLabel(status: BatteryHealthStatus): String = when (status) {
    BatteryHealthStatus.GOOD -> stringResource(R.string.health_good)
    BatteryHealthStatus.OVERHEAT -> stringResource(R.string.health_overheat)
    BatteryHealthStatus.DEAD -> stringResource(R.string.health_dead)
    BatteryHealthStatus.OVER_VOLTAGE -> stringResource(R.string.health_over_voltage)
    BatteryHealthStatus.COLD -> stringResource(R.string.health_cold)
    BatteryHealthStatus.UNKNOWN -> stringResource(R.string.health_unknown)
}

@Composable
private fun confidenceLabel(confidence: HealthConfidence, sampleCount: Int): String = when (confidence) {
    HealthConfidence.NONE -> stringResource(R.string.health_conf_none)
    HealthConfidence.LOW -> stringResource(R.string.health_conf_low, sampleCount)
    HealthConfidence.MEDIUM -> stringResource(R.string.health_conf_medium, sampleCount)
    HealthConfidence.HIGH -> stringResource(R.string.health_conf_high, sampleCount)
}

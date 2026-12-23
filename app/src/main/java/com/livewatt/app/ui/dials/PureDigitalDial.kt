package com.livewatt.app.ui.dials

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.livewatt.app.R
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.ui.theme.OledColors
import kotlin.math.abs

@Composable
fun PureDigitalDial(
    telemetry: BatteryTelemetry,
    tempUnit: TempUnit,
    accentColor: Color,
    secondaryColor: Color,
    sparklineWatts: List<Float>,
    isLandscape: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedWatts by animateFloatAsState(
        targetValue = abs(telemetry.watts).toFloat(),
        animationSpec = tween(durationMillis = 350),
        label = "pure_digital_watts"
    )
    val signPrefix = if (!telemetry.isCharging && telemetry.watts < -0.05) "−" else ""
    val formattedWatts = String.format(java.util.Locale.US, "%s%.1f", signPrefix, animatedWatts)
    val tempColor = if (telemetry.temperatureC >= 40.0) OledColors.DangerRed else accentColor

    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(horizontal = 40.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1.2f),
                verticalArrangement = Arrangement.Center
            ) {
                TierPill(
                    tier = chargeTierLabel(telemetry.chargeTier),
                    source = plugSourceLabel(telemetry.plugSource),
                    isCharging = telemetry.isCharging,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formattedWatts,
                        color = accentColor,
                        fontSize = 104.sp,
                        fontWeight = FontWeight.ExtraLight,
                        letterSpacing = (-4).sp,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "W",
                        color = secondaryColor,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 18.dp)
                    )
                }
                LiveSparkline(
                    samples = sparklineWatts,
                    accentColor = accentColor,
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(44.dp)
                        .padding(top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.width(32.dp))

            Column(
                modifier = Modifier.weight(0.8f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BatteryLevelBar(
                    levelPercent = telemetry.levelPercent,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricItem(stringResource(R.string.metric_current), formatCurrentText(telemetry.currentMa), accentColor, secondaryColor)
                    MetricItem(stringResource(R.string.metric_voltage), formatVoltageText(telemetry.voltageV), accentColor, secondaryColor)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricItem(stringResource(R.string.metric_temp), formatTempText(telemetry.temperatureC, tempUnit), tempColor, secondaryColor)
                    MetricItem(
                        stringResource(R.string.metric_peak),
                        String.format(java.util.Locale.US, "%.1f W", telemetry.peakSessionWatts),
                        accentColor,
                        secondaryColor
                    )
                }
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TierPill(
                    tier = chargeTierLabel(telemetry.chargeTier),
                    source = plugSourceLabel(telemetry.plugSource),
                    isCharging = telemetry.isCharging,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formattedWatts,
                        color = accentColor,
                        fontSize = 96.sp,
                        fontWeight = FontWeight.ExtraLight,
                        letterSpacing = (-3.5).sp,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "W",
                        color = secondaryColor,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (telemetry.isCharging && telemetry.peakSessionWatts > 0.1) {
                        stringResource(R.string.peak_inline, telemetry.peakSessionWatts)
                    } else if (telemetry.isFull) {
                        stringResource(R.string.status_full)
                    } else {
                        stringResource(R.string.status_discharging)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = secondaryColor
                )

                Spacer(modifier = Modifier.height(32.dp))

                LiveSparkline(
                    samples = sparklineWatts,
                    accentColor = accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                BatteryLevelBar(
                    levelPercent = telemetry.levelPercent,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricItem(
                        label = stringResource(R.string.metric_current),
                        value = formatCurrentText(telemetry.currentMa),
                        valueColor = accentColor,
                        labelColor = secondaryColor
                    )
                    MetricItem(
                        label = stringResource(R.string.metric_voltage),
                        value = formatVoltageText(telemetry.voltageV),
                        valueColor = accentColor,
                        labelColor = secondaryColor
                    )
                    MetricItem(
                        label = stringResource(R.string.metric_temp),
                        value = formatTempText(telemetry.temperatureC, tempUnit),
                        valueColor = tempColor,
                        labelColor = secondaryColor
                    )
                }
            }
        }
    }
}

@Composable
private fun TierPill(
    tier: String,
    source: String,
    isCharging: Boolean,
    accentColor: Color,
    secondaryColor: Color
) {
    val borderColor = if (isCharging) accentColor.copy(alpha = 0.45f) else OledColors.BorderHairline
    Box(
        modifier = Modifier
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = "${tier.uppercase()}  ·  ${source.uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            color = if (isCharging) accentColor else secondaryColor
        )
    }
}

@Composable
private fun BatteryLevelBar(
    levelPercent: Int,
    accentColor: Color,
    secondaryColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.metric_battery),
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor
            )
            Text(
                text = "$levelPercent%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = accentColor
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        ) {
            drawRoundRect(
                color = Color(0xFF1A1A1A),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
            val fraction = (levelPercent / 100f).coerceIn(0f, 1f)
            drawRoundRect(
                color = accentColor,
                size = Size(size.width * fraction, size.height),
                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
            )
        }
    }
}

@Composable
private fun MetricItem(
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color
) {
    Column {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = labelColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

@Composable
private fun LiveSparkline(
    samples: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) {
            drawLine(
                color = Color(0xFF1C1C1C),
                start = Offset(0f, size.height * 0.85f),
                end = Offset(size.width, size.height * 0.85f),
                strokeWidth = 2f
            )
            return@Canvas
        }

        val maxVal = (samples.maxOrNull() ?: 10f).coerceAtLeast(10f) * 1.15f
        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - ((value.coerceAtLeast(0f) / maxVal) * size.height * 0.88f) - 4f
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.22f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor.copy(alpha = 0.9f),
            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

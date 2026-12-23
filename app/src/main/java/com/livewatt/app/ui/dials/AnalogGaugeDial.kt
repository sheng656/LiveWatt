package com.livewatt.app.ui.dials

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.ui.theme.OledColors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Industrial Braun-inspired auto-ranging analog wattage tachometer with peak-hold marker.
 */
@Composable
fun AnalogGaugeDial(
    telemetry: BatteryTelemetry,
    tempUnit: TempUnit,
    accentColor: Color,
    secondaryColor: Color,
    isLandscape: Boolean,
    dimMode: Boolean,
    modifier: Modifier = Modifier
) {
    val maxScale = when {
        maxOf(abs(telemetry.watts), telemetry.peakSessionWatts) <= 28.0 -> 30f
        maxOf(abs(telemetry.watts), telemetry.peakSessionWatts) <= 62.0 -> 65f
        else -> 120f
    }

    val targetFraction = (abs(telemetry.watts).toFloat() / maxScale).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "analog_needle"
    )
    val peakFraction = (telemetry.peakSessionWatts.toFloat() / maxScale).coerceIn(0f, 1f)
    val tempColor = if (telemetry.temperatureC >= 40.0) OledColors.DangerRed else accentColor

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${chargeTierLabel(telemetry.chargeTier).uppercase()}  ·  0–${maxScale.toInt()}W",
            style = MaterialTheme.typography.labelMedium,
            color = secondaryColor
        )

        Box(
            modifier = if (isLandscape) {
                Modifier
                    .fillMaxHeight(0.75f)
                    .aspectRatio(1f)
            } else {
                Modifier
                    .fillMaxWidth(0.92f)
                    .aspectRatio(1f)
            },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = size.minDimension * 0.045f
                val inset = strokeW * 1.4f
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val arcTopLeft = Offset(inset, inset)
                val startAngle = 135f
                val sweepTotal = 270f
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = arcSize.width / 2f

                // Track arc
                drawArc(
                    color = if (dimMode) Color(0xFF101010) else Color(0xFF1C1C1C),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Active power arc
                drawArc(
                    color = accentColor,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * animatedFraction,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Graduated dial ticks
                val majorTicks = 6
                val minorPerMajor = 4
                val totalTicks = majorTicks * minorPerMajor
                for (i in 0..totalTicks) {
                    val f = i.toFloat() / totalTicks
                    val angleRad = Math.toRadians((startAngle + sweepTotal * f).toDouble())
                    val isMajor = i % minorPerMajor == 0
                    val innerR = radius - strokeW * (if (isMajor) 1.55f else 1.0f)
                    val outerR = radius - strokeW * 0.6f
                    val p1 = Offset(
                        center.x + (cos(angleRad) * innerR).toFloat(),
                        center.y + (sin(angleRad) * innerR).toFloat()
                    )
                    val p2 = Offset(
                        center.x + (cos(angleRad) * outerR).toFloat(),
                        center.y + (sin(angleRad) * outerR).toFloat()
                    )
                    drawLine(
                        color = if (isMajor) secondaryColor else secondaryColor.copy(alpha = 0.4f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (isMajor) 4f else 2f,
                        cap = StrokeCap.Round
                    )
                }

                // Peak hold marker
                if (peakFraction > 0.02f) {
                    val peakRad = Math.toRadians((startAngle + sweepTotal * peakFraction).toDouble())
                    val markerPos = Offset(
                        center.x + (cos(peakRad) * radius).toFloat(),
                        center.y + (sin(peakRad) * radius).toFloat()
                    )
                    drawCircle(
                        color = OledColors.WarningAmber,
                        radius = strokeW * 0.38f,
                        center = markerPos
                    )
                }

                // Needle
                val needleRad = Math.toRadians((startAngle + sweepTotal * animatedFraction).toDouble())
                val needleEnd = Offset(
                    center.x + (cos(needleRad) * (radius - strokeW * 1.65f)).toFloat(),
                    center.y + (sin(needleRad) * (radius - strokeW * 1.65f)).toFloat()
                )
                drawLine(
                    color = accentColor,
                    start = center,
                    end = needleEnd,
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.Black,
                    radius = strokeW * 0.7f,
                    center = center
                )
                drawCircle(
                    color = accentColor,
                    radius = strokeW * 0.38f,
                    center = center
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = if (isLandscape) 86.dp else 112.dp)
            ) {
                Text(
                    text = formatWattNumber(telemetry),
                    color = accentColor,
                    fontSize = if (isLandscape) 30.sp else 38.sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "WATTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryColor
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${telemetry.levelPercent}%",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                color = accentColor
            )
            Text(
                text = formatCurrentText(telemetry.currentMa),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                color = secondaryColor
            )
            Text(
                text = formatTempText(telemetry.temperatureC, tempUnit),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                color = tempColor
            )
        }
    }
}

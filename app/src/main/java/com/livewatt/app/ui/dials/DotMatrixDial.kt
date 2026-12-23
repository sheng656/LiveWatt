package com.livewatt.app.ui.dials

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.ui.theme.OledColors

/**
 * Nothing-inspired 5x7 LED dot-matrix OLED dial drawn purely with Canvas primitives.
 */
@Composable
fun DotMatrixDial(
    telemetry: BatteryTelemetry,
    tempUnit: TempUnit,
    accentColor: Color,
    secondaryColor: Color,
    isLandscape: Boolean,
    dimMode: Boolean,
    modifier: Modifier = Modifier
) {
    val wattString = "${formatWattNumber(telemetry)}W"
    val offDotColor = if (dimMode) Color(0xFF0A0A0A) else Color(0xFF151515)
    val tempColor = if (telemetry.temperatureC >= 40.0) OledColors.DangerRed else accentColor

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = if (isLandscape) 40.dp else 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${chargeTierLabel(telemetry.chargeTier).uppercase()} // ${plugSourceLabel(telemetry.plugSource).uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            color = secondaryColor
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DotMatrixTextCanvas(
                text = wattString,
                onColor = accentColor,
                offColor = offDotColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLandscape) 150.dp else 130.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            DotMatrixProgressBar(
                percent = telemetry.levelPercent,
                onColor = accentColor,
                offColor = offDotColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DotStat(text = formatCurrentText(telemetry.currentMa), color = accentColor)
            DotStat(text = formatVoltageText(telemetry.voltageV), color = secondaryColor)
            DotStat(text = formatTempText(telemetry.temperatureC, tempUnit), color = tempColor)
            DotStat(text = "${telemetry.levelPercent}%", color = accentColor)
        }
    }
}

@Composable
private fun DotStat(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
        color = color
    )
}

@Composable
private fun DotMatrixProgressBar(
    percent: Int,
    onColor: Color,
    offColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cols = 25
        val spacingX = size.width / cols
        val radius = (minOf(spacingX, size.height) * 0.34f)
        val litCols = ((percent / 100f) * cols).toInt().coerceIn(0, cols)
        val centerY = size.height / 2f

        for (i in 0 until cols) {
            val cx = i * spacingX + spacingX / 2f
            val isLit = i < litCols
            if (isLit) {
                drawCircle(
                    color = onColor.copy(alpha = 0.25f),
                    radius = radius * 1.45f,
                    center = Offset(cx, centerY)
                )
            }
            drawCircle(
                color = if (isLit) onColor else offColor,
                radius = radius,
                center = Offset(cx, centerY)
            )
        }
    }
}

@Composable
private fun DotMatrixTextCanvas(
    text: String,
    onColor: Color,
    offColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val charCols = 5
        val charRows = 7
        val gapCols = 1
        val totalCols = text.length * charCols + (text.length - 1).coerceAtLeast(0) * gapCols
        if (totalCols <= 0) return@Canvas

        val cellW = size.width / totalCols
        val cellH = size.height / charRows
        val cell = minOf(cellW, cellH)
        val gridW = cell * totalCols
        val gridH = cell * charRows
        val startX = (size.width - gridW) / 2f
        val startY = (size.height - gridH) / 2f
        val dotRadius = cell * 0.38f

        var colCursor = 0
        text.forEach { ch ->
            val bitmap = DOT_FONT[ch.uppercaseChar()] ?: DOT_FONT[' ']!!
            for (r in 0 until charRows) {
                val rowPattern = bitmap[r]
                for (c in 0 until charCols) {
                    val isOn = rowPattern[c] == '1'
                    val cx = startX + (colCursor + c + 0.5f) * cell
                    val cy = startY + (r + 0.5f) * cell
                    if (isOn) {
                        drawCircle(
                            color = onColor.copy(alpha = 0.18f),
                            radius = dotRadius * 1.55f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = onColor,
                            radius = dotRadius,
                            center = Offset(cx, cy)
                        )
                    } else {
                        drawCircle(
                            color = offColor,
                            radius = dotRadius * 0.85f,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
            colCursor += charCols + gapCols
        }
    }
}

private val DOT_FONT: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    '.' to listOf("00000", "00000", "00000", "00000", "00000", "01100", "01100"),
    'W' to listOf("10001", "10001", "10001", "10101", "10101", "11011", "10001"),
    ' ' to listOf("00000", "00000", "00000", "00000", "00000", "00000", "00000")
)

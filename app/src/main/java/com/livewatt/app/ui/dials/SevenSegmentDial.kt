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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.ui.theme.OledColors

/**
 * Retro slanted 7-segment LED display with subtle unlit ghost segments on pure black OLED.
 */
@Composable
fun SevenSegmentDial(
    telemetry: BatteryTelemetry,
    tempUnit: TempUnit,
    accentColor: Color,
    secondaryColor: Color,
    isLandscape: Boolean,
    dimMode: Boolean,
    modifier: Modifier = Modifier
) {
    val wattText = formatWattNumber(telemetry)
    val ghostColor = if (dimMode) Color(0xFF0A0A0A) else Color(0xFF141414)
    val tempColor = if (telemetry.temperatureC >= 40.0) OledColors.DangerRed else accentColor

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = if (isLandscape) 40.dp else 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "LIVEWATT // LED-7",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryColor
            )
            Text(
                text = chargeTierLabel(telemetry.chargeTier).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = accentColor
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SevenSegmentDisplayCanvas(
                value = wattText,
                onColor = accentColor,
                ghostColor = ghostColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLandscape) 150.dp else 135.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "WATTS",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryColor
            )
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

@Composable
private fun SevenSegmentDisplayCanvas(
    value: String,
    onColor: Color,
    ghostColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val tokens = value.toList()
        val digitCount = tokens.count { it != '.' }.coerceAtLeast(1)
        val dotCount = tokens.count { it == '.' }
        val digitHeight = size.height * 0.92f
        val digitWidth = minOf(digitHeight * 0.56f, size.width / (digitCount + dotCount * 0.35f + (digitCount - 1) * 0.22f))
        val thickness = digitWidth * 0.17f
        val gap = digitWidth * 0.22f
        val dotSpace = digitWidth * 0.32f
        val totalWidth = digitCount * digitWidth + (digitCount - 1).coerceAtLeast(0) * gap + dotCount * dotSpace

        var x = (size.width - totalWidth) / 2f
        val y = (size.height - digitHeight) / 2f

        tokens.forEach { ch ->
            if (ch == '.') {
                drawCircle(
                    color = onColor.copy(alpha = 0.24f),
                    radius = thickness * 0.9f,
                    center = Offset(x + dotSpace * 0.35f, y + digitHeight - thickness * 0.55f)
                )
                drawCircle(
                    color = onColor,
                    radius = thickness * 0.55f,
                    center = Offset(x + dotSpace * 0.35f, y + digitHeight - thickness * 0.55f)
                )
                x += dotSpace
            } else {
                val mask = SEGMENT_MASKS[ch] ?: 0
                drawSevenSegDigit(
                    originX = x,
                    originY = y,
                    width = digitWidth,
                    height = digitHeight,
                    thickness = thickness,
                    activeMask = mask,
                    onColor = onColor,
                    ghostColor = ghostColor
                )
                x += digitWidth + gap
            }
        }
    }
}

private fun DrawScope.drawSevenSegDigit(
    originX: Float,
    originY: Float,
    width: Float,
    height: Float,
    thickness: Float,
    activeMask: Int,
    onColor: Color,
    ghostColor: Color
) {
    val halfH = height / 2f
    val pad = thickness * 0.2f

    // Subtle italic slant for authentic LED hardware look
    val skewTop = width * 0.08f
    val skewMid = width * 0.04f

    fun hSeg(yTop: Float, xShift: Float, active: Boolean) {
        val color = if (active) onColor else ghostColor
        val path = Path().apply {
            moveTo(originX + xShift + thickness * 0.5f + pad, yTop)
            lineTo(originX + xShift + width - thickness * 0.5f - pad, yTop)
            lineTo(originX + xShift + width - pad, yTop + thickness * 0.5f)
            lineTo(originX + xShift + width - thickness * 0.5f - pad, yTop + thickness)
            lineTo(originX + xShift + thickness * 0.5f + pad, yTop + thickness)
            lineTo(originX + xShift + pad, yTop + thickness * 0.5f)
            close()
        }
        if (active) drawPath(path, color = onColor.copy(alpha = 0.16f))
        drawPath(path, color = color)
    }

    fun vSeg(xLeft: Float, yTop: Float, segH: Float, xBottomShift: Float, active: Boolean) {
        val color = if (active) onColor else ghostColor
        val path = Path().apply {
            moveTo(xLeft + thickness * 0.5f, yTop + pad)
            lineTo(xLeft + thickness, yTop + thickness * 0.5f + pad)
            lineTo(xLeft + thickness - xBottomShift, yTop + segH - thickness * 0.5f - pad)
            lineTo(xLeft + thickness * 0.5f - xBottomShift, yTop + segH - pad)
            lineTo(xLeft - xBottomShift, yTop + segH - thickness * 0.5f - pad)
            lineTo(xLeft, yTop + thickness * 0.5f + pad)
            close()
        }
        if (active) drawPath(path, color = onColor.copy(alpha = 0.16f))
        drawPath(path, color = color)
    }

    // Bitmask: A=1, B=2, C=4, D=8, E=16, F=32, G=64
    hSeg(originY, skewTop, (activeMask and 1) != 0) // A
    vSeg(originX + width - thickness + skewTop, originY, halfH, skewMid, (activeMask and 2) != 0) // B
    vSeg(originX + width - thickness + skewMid, originY + halfH, halfH, skewMid, (activeMask and 4) != 0) // C
    hSeg(originY + height - thickness, 0f, (activeMask and 8) != 0) // D
    vSeg(originX + skewMid, originY + halfH, halfH, skewMid, (activeMask and 16) != 0) // E
    vSeg(originX + skewTop, originY, halfH, skewMid, (activeMask and 32) != 0) // F
    hSeg(originY + halfH - thickness * 0.5f, skewMid, (activeMask and 64) != 0) // G
}

private val SEGMENT_MASKS = mapOf(
    '0' to 0b0111111,
    '1' to 0b0000110,
    '2' to 0b1011011,
    '3' to 0b1001111,
    '4' to 0b1100110,
    '5' to 0b1101101,
    '6' to 0b1111101,
    '7' to 0b0000111,
    '8' to 0b1111111,
    '9' to 0b1101111
)

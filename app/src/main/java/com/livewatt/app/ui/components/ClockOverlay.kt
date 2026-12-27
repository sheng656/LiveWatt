package com.livewatt.app.ui.components

import android.text.format.DateFormat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.livewatt.app.domain.model.ClockScale
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClockOverlay(
    showSeconds: Boolean,
    scale: ClockScale,
    color: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val pattern = remember(is24Hour, showSeconds) {
        when {
            is24Hour && showSeconds -> "HH:mm:ss"
            is24Hour -> "HH:mm"
            showSeconds -> "h:mm:ss a"
            else -> "h:mm a"
        }
    }
    val formatter = remember(pattern) { SimpleDateFormat(pattern, Locale.getDefault()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(showSeconds) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val delayMs = if (showSeconds) 1_000L else (60_000L - (nowMillis % 60_000L)).coerceAtLeast(1_000L)
            delay(delayMs)
        }
    }

    val fontSize = when (scale) {
        ClockScale.SMALL -> 13.sp
        ClockScale.MEDIUM -> 18.sp
        ClockScale.LARGE -> 24.sp
    }

    Text(
        text = formatter.format(Date(nowMillis)),
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = fontSize,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.5.sp,
            fontFeatureSettings = "tnum"
        ),
        color = color,
        modifier = modifier
    )
}

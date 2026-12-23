package com.livewatt.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Slowly orbits content within a ±12dp diamond every 60s to prevent OLED static burn-in
 * during overnight charging sessions.
 */
fun Modifier.oledBurnInShift(enabled: Boolean): Modifier = composed {
    if (!enabled) return@composed this

    val waypoints = remember {
        listOf(
            Offset(0f, 0f),
            Offset(10f, -6f),
            Offset(6f, 10f),
            Offset(-10f, 6f),
            Offset(-6f, -10f),
            Offset(0f, -12f),
            Offset(12f, 0f),
            Offset(0f, 12f),
            Offset(-12f, 0f)
        )
    }
    var index by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            index = (index + 1) % waypoints.size
        }
    }

    val targetOffset by animateOffsetAsState(
        targetValue = waypoints[index],
        animationSpec = tween(durationMillis = 4_000, easing = LinearEasing),
        label = "oled_burn_in_offset"
    )

    this.offset {
        IntOffset(
            x = targetOffset.x.dpToPxRounded(this),
            y = targetOffset.y.dpToPxRounded(this)
        )
    }
}

private fun Float.dpToPxRounded(density: androidx.compose.ui.unit.Density): Int =
    with(density) { (this@dpToPxRounded * this.density).roundToInt() }

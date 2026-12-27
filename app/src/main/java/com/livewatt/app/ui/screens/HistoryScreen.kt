package com.livewatt.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.livewatt.app.R
import com.livewatt.app.data.db.ChargingDao
import com.livewatt.app.data.db.ChargingSampleEntity
import com.livewatt.app.data.db.ChargingSessionEntity
import com.livewatt.app.domain.model.TempUnit
import com.livewatt.app.domain.model.formatTemperature
import com.livewatt.app.domain.model.tempUnitSymbol
import com.livewatt.app.ui.theme.OledColors
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun HistoryScreen(
    dao: ChargingDao,
    tempUnit: TempUnit,
    accentColor: Color,
    isProUnlocked: Boolean,
    onDeleteSession: (Long) -> Unit,
    onOpenPaywall: () -> Unit,
    onBack: () -> Unit
) {
    val sessions by dao.observeSessions().collectAsState(initial = emptyList())
    var selectedSessionId by remember(sessions) { mutableStateOf(sessions.firstOrNull()?.id) }

    val activeSession = sessions.firstOrNull { it.id == selectedSessionId } ?: sessions.firstOrNull()
    val realSamples by if (activeSession != null) {
        dao.observeSamplesForSession(activeSession.id).collectAsState(initial = emptyList())
    } else {
        remember { mutableStateOf(emptyList()) }
    }

    val previewSamples = remember { buildPreviewSamples() }
    val chartSamples = if (!isProUnlocked) previewSamples else realSamples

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
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.headlineSmall,
                color = OledColors.TextPrimary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DualAxisPowerTempChart(
                    samples = chartSamples,
                    tempUnit = tempUnit,
                    accentColor = accentColor,
                    isPreview = !isProUnlocked,
                    onOpenPaywall = onOpenPaywall
                )
            }

            if (!isProUnlocked) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OledColors.SurfaceCard,
                        border = BorderStroke(1.dp, OledColors.WarningAmber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = OledColors.WarningAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.history_pro_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OledColors.TextPrimary
                                )
                            }
                            Text(
                                text = stringResource(R.string.history_pro_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = OledColors.TextSecondary
                            )
                            Button(
                                onClick = onOpenPaywall,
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
            } else if (sessions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OledColors.SurfaceCard,
                        border = BorderStroke(1.dp, OledColors.BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = OledColors.TextSecondary,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    SessionCard(
                        session = session,
                        isSelected = session.id == activeSession?.id,
                        tempUnit = tempUnit,
                        accentColor = accentColor,
                        onSelect = { selectedSessionId = session.id },
                        onDelete = { onDeleteSession(session.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DualAxisPowerTempChart(
    samples: List<ChargingSampleEntity>,
    tempUnit: TempUnit,
    accentColor: Color,
    isPreview: Boolean,
    onOpenPaywall: () -> Unit
) {
    var scrubIndex by remember(samples) { mutableStateOf<Int?>(null) }
    val selectedSample = scrubIndex?.let { samples.getOrNull(it) } ?: samples.lastOrNull()
    val tempColor = OledColors.WarningAmber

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPreview) stringResource(R.string.history_sample_curve) else stringResource(R.string.history_curve_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = OledColors.TextSecondary
                )
                if (!isPreview && selectedSample != null) {
                    val tempVal = formatTemperature(selectedSample.tempC, tempUnit)
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1fW · %.1f%s · %d%%",
                            selectedSample.watts,
                            tempVal,
                            tempUnitSymbol(tempUnit),
                            selectedSample.levelPercent
                        ),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = accentColor
                    )
                }
            }

            if (samples.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.history_no_samples),
                        style = MaterialTheme.typography.bodySmall,
                        color = OledColors.TextMuted
                    )
                }
            } else {
                val interactionModifier = if (isPreview) {
                    Modifier
                } else {
                    Modifier
                        .pointerInput(samples) {
                            detectTapGestures { offset ->
                                val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                scrubIndex = (ratio * (samples.size - 1)).roundToInt()
                            }
                        }
                        .pointerInput(samples) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    scrubIndex = (ratio * (samples.size - 1)).roundToInt()
                                }
                            )
                        }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                            .then(interactionModifier)
                    ) {
                        val maxW = (samples.maxOfOrNull { it.watts } ?: 20.0).coerceAtLeast(15.0) * 1.15
                        val minT = (samples.minOfOrNull { it.tempC } ?: 25.0) - 2.0
                        val maxT = (samples.maxOfOrNull { it.tempC } ?: 40.0) + 2.0
                        val tempRange = (maxT - minT).coerceAtLeast(5.0)
                        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)

                        // Subtle horizontal gridlines
                        for (i in 0..3) {
                            val y = size.height * (i / 3f)
                            drawLine(
                                color = Color(0xFF1A1A1A),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                        }

                        val wattLine = Path()
                        val wattFill = Path()
                        val tempLine = Path()

                        samples.forEachIndexed { idx, s ->
                            val x = idx * stepX
                            val wy = size.height - ((s.watts / maxW).toFloat() * size.height * 0.9f) - 4f
                            val ty = size.height - (((s.tempC - minT) / tempRange).toFloat() * size.height * 0.85f) - 8f
                            if (idx == 0) {
                                wattLine.moveTo(x, wy)
                                wattFill.moveTo(x, size.height)
                                wattFill.lineTo(x, wy)
                                tempLine.moveTo(x, ty)
                            } else {
                                wattLine.lineTo(x, wy)
                                wattFill.lineTo(x, wy)
                                tempLine.lineTo(x, ty)
                            }
                        }
                        wattFill.lineTo(size.width, size.height)
                        wattFill.close()

                        drawPath(
                            path = wattFill,
                            brush = Brush.verticalGradient(
                                listOf(accentColor.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = wattLine,
                            color = accentColor,
                            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = tempLine,
                            color = tempColor.copy(alpha = 0.85f),
                            style = Stroke(
                                width = 2.5f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        )

                        if (!isPreview) {
                            scrubIndex?.let { idx ->
                                val safeIdx = idx.coerceIn(0, samples.lastIndex)
                                val x = safeIdx * stepX
                                drawLine(
                                    color = Color.White.copy(alpha = 0.45f),
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = 2f
                                )
                                val wy = size.height - ((samples[safeIdx].watts / maxW).toFloat() * size.height * 0.9f) - 4f
                                drawCircle(color = accentColor, radius = 7f, center = Offset(x, wy))
                            }
                        }
                    }

                    if (isPreview) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.58f))
                                .clickable(onClick = onOpenPaywall),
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
                                        text = "PRO · ${stringResource(R.string.history_sample_curve)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = OledColors.WarningAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LegendDot(color = accentColor, label = stringResource(R.string.legend_watts))
                LegendDot(color = tempColor, label = stringResource(R.string.legend_temp))
                if (!isPreview) {
                    Text(
                        text = stringResource(R.string.history_drag_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = OledColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(999.dp))
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OledColors.TextSecondary
        )
    }
}

@Composable
private fun SessionCard(
    session: ChargingSessionEntity,
    isSelected: Boolean,
    tempUnit: TempUnit,
    accentColor: Color,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormatter = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val durationMin = ((session.endedAtMillis - session.startedAtMillis) / 60_000L).coerceAtLeast(1L)
    val tempText = String.format(
        Locale.US,
        "%.1f%s",
        formatTemperature(session.peakTempC, tempUnit),
        tempUnitSymbol(tempUnit)
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = OledColors.SurfaceCard,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) accentColor else OledColors.BorderHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "${session.startLevel}% → ${session.endLevel}%  ·  ${durationMin}m",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = OledColors.TextPrimary
                )
                Text(
                    text = "${dateFormatter.format(Date(session.startedAtMillis))} · ${session.plugSource}",
                    style = MaterialTheme.typography.bodySmall,
                    color = OledColors.TextSecondary
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "PEAK %.1fW  ·  AVG %.1fW  ·  %s",
                        session.peakWatts,
                        session.avgWatts,
                        tempText
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = accentColor
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = OledColors.TextMuted
                )
            }
        }
    }
}

private fun buildPreviewSamples(): List<ChargingSampleEntity> {
    val start = System.currentTimeMillis() - 45 * 60_000L
    return (0 until 32).map { idx ->
        val f = idx / 31.0
        val watts = when {
            f < 0.1 -> 20.0 + f * 240.0
            f < 0.5 -> 44.0 - (f - 0.1) * 18.0
            else -> 36.8 * (1.0 - (f - 0.5) * 1.35).coerceAtLeast(0.2)
        } + sin(idx * 0.8) * 1.1
        val temp = 29.0 + f * 9.5 - if (f > 0.65) (f - 0.65) * 10.0 else 0.0
        ChargingSampleEntity(
            sessionId = -1L,
            timestampMillis = start + idx * 80_000L,
            watts = watts.coerceAtLeast(4.0),
            currentMa = (watts / 4.2) * 1000.0,
            voltageMv = 4200,
            tempC = temp,
            levelPercent = 20 + (f * 65).toInt()
        )
    }
}

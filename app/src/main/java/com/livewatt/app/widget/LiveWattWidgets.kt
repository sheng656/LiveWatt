package com.livewatt.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.livewatt.app.LiveWattApp
import com.livewatt.app.MainActivity
import com.livewatt.app.R
import com.livewatt.app.domain.ChargeEtaCalculator
import com.livewatt.app.domain.model.BatteryTelemetry
import com.livewatt.app.domain.model.ChargeTier
import com.livewatt.app.domain.model.formatTemperature
import com.livewatt.app.domain.model.tempUnitSymbol
import java.util.Locale
import kotlin.math.abs

object WidgetUpdater {

    @Volatile
    private var lastUpdateAtMs: Long = 0L

    fun updateAll(context: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        // Throttle periodic updates to >= 15s to protect battery on home screens
        if (!force && (now - lastUpdateAtMs) < MIN_UPDATE_INTERVAL_MS) return
        lastUpdateAtMs = now

        val app = context.applicationContext as? LiveWattApp ?: return
        val container = app.container
        val telemetry = container.telemetry.value
        val prefs = container.preferencesState.value
        val health = container.batteryHealthSummary.value
        val design = container.designCapacityInfo.value
        val effectiveCapacity = health.estimatedCapacityMah ?: design.capacityMah

        val manager = AppWidgetManager.getInstance(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            301,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val tempText = String.format(
            Locale.US,
            "%.1f%s",
            formatTemperature(telemetry.temperatureC, prefs.tempUnit),
            tempUnitSymbol(prefs.tempUnit)
        )
        val accentHex = resolveHexColor(telemetry, prefs.tierColorEnabled, prefs.accentPalette.hexColor, prefs.isProUnlocked)

        // Minimal 2x1 (FREE)
        val minimalIds = manager.getAppWidgetIds(ComponentName(context, MinimalWidgetProvider::class.java))
        if (minimalIds.isNotEmpty()) {
            val views = RemoteViews(context.packageName, R.layout.widget_minimal).apply {
                setOnClickPendingIntent(R.id.widget_root, openAppIntent)
                setTextViewText(R.id.widget_watts, String.format(Locale.US, "%.1f W", abs(telemetry.watts)))
                setTextColor(R.id.widget_watts, accentHex)
                setTextViewText(R.id.widget_status, if (telemetry.isCharging) telemetry.plugSource.name else "IDLE")
                setTextViewText(R.id.widget_level, "${telemetry.levelPercent}%")
                setTextViewText(R.id.widget_temp, tempText)
            }
            manager.updateAppWidget(minimalIds, views)
        }

        // Dashboard 4x2 (PRO)
        val dashboardIds = manager.getAppWidgetIds(ComponentName(context, DashboardWidgetProvider::class.java))
        if (dashboardIds.isNotEmpty()) {
            val views = RemoteViews(context.packageName, R.layout.widget_dashboard).apply {
                setOnClickPendingIntent(R.id.widget_root, openAppIntent)
                if (!prefs.isProUnlocked) {
                    setViewVisibility(R.id.widget_content, View.GONE)
                    setViewVisibility(R.id.widget_locked, View.VISIBLE)
                } else {
                    setViewVisibility(R.id.widget_content, View.VISIBLE)
                    setViewVisibility(R.id.widget_locked, View.GONE)
                    setTextViewText(R.id.widget_watts, String.format(Locale.US, "%.1f W", abs(telemetry.watts)))
                    setTextColor(R.id.widget_watts, accentHex)
                    setTextViewText(R.id.widget_level, "${telemetry.levelPercent}%")
                    setProgressBar(R.id.widget_progress, 100, telemetry.levelPercent, false)
                    setTextViewText(
                        R.id.widget_metrics_left,
                        String.format(Locale.US, "%.0f mA · %.2f V", telemetry.currentMa, telemetry.voltageV)
                    )
                    setTextViewText(R.id.widget_temp, tempText)
                    val eta = ChargeEtaCalculator.estimateMinutesToTarget(telemetry, 100, effectiveCapacity)
                    setTextViewText(
                        R.id.widget_eta,
                        eta?.let { "→100% ${ChargeEtaCalculator.formatMinutes(it)}" }
                            ?: if (telemetry.isFull) "FULL" else "IDLE"
                    )
                    val healthStr = health.healthPercent?.let { String.format(Locale.US, "SOH %.0f%%", it) }
                        ?: telemetry.health.name
                    setTextViewText(R.id.widget_health, healthStr)
                }
            }
            manager.updateAppWidget(dashboardIds, views)
        }

        // Dot Matrix 2x2 (PRO)
        val dotIds = manager.getAppWidgetIds(ComponentName(context, DotMatrixWidgetProvider::class.java))
        if (dotIds.isNotEmpty()) {
            val views = RemoteViews(context.packageName, R.layout.widget_dotmatrix).apply {
                setOnClickPendingIntent(R.id.widget_root, openAppIntent)
                if (!prefs.isProUnlocked) {
                    setViewVisibility(R.id.widget_content, View.GONE)
                    setViewVisibility(R.id.widget_locked, View.VISIBLE)
                } else {
                    setViewVisibility(R.id.widget_content, View.VISIBLE)
                    setViewVisibility(R.id.widget_locked, View.GONE)
                    setTextViewText(R.id.widget_watts, String.format(Locale.US, "%.1fW", abs(telemetry.watts)))
                    setTextColor(R.id.widget_watts, accentHex)
                    val litDots = ((telemetry.levelPercent / 100f) * 10).toInt().coerceIn(0, 10)
                    val dotBar = "●".repeat(litDots) + "○".repeat(10 - litDots)
                    setTextViewText(R.id.widget_dot_bar, dotBar)
                    setTextColor(R.id.widget_dot_bar, accentHex)
                    setTextViewText(R.id.widget_sub, "${telemetry.levelPercent}% · $tempText")
                }
            }
            manager.updateAppWidget(dotIds, views)
        }
    }

    private fun resolveHexColor(
        telemetry: BatteryTelemetry,
        tierColorEnabled: Boolean,
        paletteHex: Long,
        isPro: Boolean
    ): Int {
        if (!tierColorEnabled) return if (isPro) paletteHex.toInt() else 0xFFFFFFFF.toInt()
        if (telemetry.temperatureC >= 40.0) return 0xFFFF453A.toInt()
        if (isPro && paletteHex != 0xFFFFFFFFL) return paletteHex.toInt()
        return when (telemetry.chargeTier) {
            ChargeTier.IDLE, ChargeTier.TRICKLE -> 0xFFB0B0B0.toInt()
            ChargeTier.STANDARD, ChargeTier.FAST -> 0xFFFFB020.toInt()
            ChargeTier.SUPER_FAST -> 0xFF32D2FF.toInt()
            ChargeTier.HYPER_FAST -> 0xFF34C759.toInt()
        }
    }

    private const val MIN_UPDATE_INTERVAL_MS = 15_000L
}

class MinimalWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdater.updateAll(context, force = true)
    }
}

class DashboardWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdater.updateAll(context, force = true)
    }
}

class DotMatrixWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetUpdater.updateAll(context, force = true)
    }
}

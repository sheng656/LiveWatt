package com.livewatt.app.dream

import android.service.dreams.DreamService
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.livewatt.app.LiveWattApp
import com.livewatt.app.domain.model.AccentPalette
import com.livewatt.app.domain.model.ClockPosition
import com.livewatt.app.domain.model.ClockScale
import com.livewatt.app.domain.model.DialTheme
import com.livewatt.app.ui.components.ClockOverlay
import com.livewatt.app.ui.components.oledBurnInShift
import com.livewatt.app.ui.dials.DialRenderer
import com.livewatt.app.ui.dials.resolveDialAccentColor
import com.livewatt.app.ui.theme.LiveWattTheme

/**
 * Android native Screensaver (Daydream) that triggers automatically while charging/docked
 * with zero dangerous permissions, rendering the user's selected pure-black OLED dial.
 */
class LiveWattDreamService : DreamService() {

    private var lifecycleOwner: DreamLifecycleOwner? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val container = (application as LiveWattApp).container
        val prefs = container.preferencesState.value

        isInteractive = true
        isFullscreen = true
        isScreenBright = !prefs.dimScreenMode

        val owner = DreamLifecycleOwner()
        owner.onCreate()
        lifecycleOwner = owner

        // ComposeView requires Lifecycle/SavedState/ViewModel owners attached to the Dream decorView
        window.decorView.setViewTreeLifecycleOwner(owner)
        window.decorView.setViewTreeSavedStateRegistryOwner(owner)
        window.decorView.setViewTreeViewModelStoreOwner(owner)

        val composeView = ComposeView(this).apply {
            setContent {
                val telemetry by container.telemetry.collectAsState()
                val preferences by container.preferencesState.collectAsState()
                val sparkline by container.sessionRecorder.sparklineWatts.collectAsState()

                val effectiveTheme = if (preferences.selectedTheme.isPro && !preferences.isProUnlocked) {
                    DialTheme.PURE_DIGITAL
                } else {
                    preferences.selectedTheme
                }
                val effectiveAccent = if (preferences.accentPalette.isPro && !preferences.isProUnlocked) {
                    AccentPalette.PURE_WHITE
                } else {
                    preferences.accentPalette
                }

                val accentColor = resolveDialAccentColor(
                    telemetry = telemetry,
                    accentPalette = preferences.accentPalette,
                    isProUnlocked = preferences.isProUnlocked,
                    tierColorEnabled = preferences.tierColorEnabled
                )
                val clockPosition = if (preferences.isProUnlocked) preferences.clockPosition else ClockPosition.TOP
                val clockScale = if (preferences.isProUnlocked) preferences.clockScale else ClockScale.SMALL
                val clockShowSeconds = preferences.isProUnlocked && preferences.clockShowSeconds

                LiveWattTheme(accentPalette = effectiveAccent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .oledBurnInShift(enabled = true)
                    ) {
                        DialRenderer(
                            theme = effectiveTheme,
                            telemetry = telemetry,
                            tempUnit = preferences.tempUnit,
                            accentColor = accentColor,
                            sparklineWatts = sparkline,
                            dimMode = preferences.dimScreenMode
                        )
                        if (preferences.clockOverlayEnabled) {
                            ClockOverlay(
                                showSeconds = clockShowSeconds,
                                scale = clockScale,
                                color = if (preferences.dimScreenMode) Color(0xFF5A5A5A) else Color(0xFF9A9A9A),
                                modifier = Modifier
                                    .align(
                                        if (clockPosition == ClockPosition.TOP) Alignment.TopCenter else Alignment.BottomCenter
                                    )
                                    .padding(
                                        top = if (clockPosition == ClockPosition.TOP) 18.dp else 0.dp,
                                        bottom = if (clockPosition == ClockPosition.BOTTOM) 18.dp else 0.dp
                                    )
                            )
                        }
                    }
                }
            }
        }
        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleOwner?.onStart()
        lifecycleOwner?.onResume()
    }

    override fun onDreamingStopped() {
        lifecycleOwner?.onPause()
        lifecycleOwner?.onStop()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        super.onDetachedFromWindow()
    }

    private class DreamLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val registry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = registry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        fun onCreate() {
            savedStateController.performRestore(null)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }

        fun onStart() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }

        fun onResume() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun onPause() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }

        fun onStop() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }

        fun onDestroy() {
            registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }
}

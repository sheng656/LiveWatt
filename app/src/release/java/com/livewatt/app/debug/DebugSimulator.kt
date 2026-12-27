package com.livewatt.app.debug

import androidx.compose.runtime.Composable
import com.livewatt.app.AppContainer
import com.livewatt.app.domain.model.RawBatterySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Compile-time no-op stub for release builds so no simulation hooks or UI ship to Google Play.
 */
object DebugSimulator {
    const val isAvailable: Boolean = false

    val overrideSnapshot: StateFlow<RawBatterySnapshot?> = MutableStateFlow(null).asStateFlow()
    val proOverride: StateFlow<Boolean?> = MutableStateFlow(null).asStateFlow()
    val designCapacityOverrideMah: StateFlow<Int?> = MutableStateFlow(null).asStateFlow()
}

@Composable
fun DebugSimulatorSection(container: AppContainer) = Unit

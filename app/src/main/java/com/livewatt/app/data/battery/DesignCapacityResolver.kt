package com.livewatt.app.data.battery

import android.annotation.SuppressLint
import android.content.Context
import com.livewatt.app.domain.model.DesignCapacityInfo
import com.livewatt.app.domain.model.DesignCapacitySource

/**
 * Resolves battery design capacity preferring explicit user input, then Android's
 * PowerProfile metadata via reflection, and returning null rather than guessing.
 */
object DesignCapacityResolver {

    private const val MIN_VALID_MAH = 500.0
    private const val MAX_VALID_MAH = 20_000.0

    fun resolve(context: Context, manualCapacityMah: Int?): DesignCapacityInfo {
        if (manualCapacityMah != null && manualCapacityMah.toDouble() in MIN_VALID_MAH..MAX_VALID_MAH) {
            return DesignCapacityInfo(
                capacityMah = manualCapacityMah.toDouble(),
                source = DesignCapacitySource.MANUAL
            )
        }

        val reflected = readPowerProfileCapacityMah(context)
        return if (reflected != null && reflected in MIN_VALID_MAH..MAX_VALID_MAH) {
            DesignCapacityInfo(
                capacityMah = reflected,
                source = DesignCapacitySource.POWER_PROFILE
            )
        } else {
            DesignCapacityInfo(
                capacityMah = null,
                source = DesignCapacitySource.UNAVAILABLE
            )
        }
    }

    @SuppressLint("PrivateApi")
    private fun readPowerProfileCapacityMah(context: Context): Double? {
        return runCatching {
            val clazz = Class.forName("com.android.internal.os.PowerProfile")
            val ctor = clazz.getConstructor(Context::class.java)
            val profile = ctor.newInstance(context)
            val method = clazz.getMethod("getBatteryCapacity")
            val raw = method.invoke(profile) as? Double
            raw?.takeIf { it.isFinite() && it in MIN_VALID_MAH..MAX_VALID_MAH }
        }.getOrNull()
    }
}

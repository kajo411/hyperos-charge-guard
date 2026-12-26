package com.kajo.chargeguard.control

import android.content.Context
import java.util.concurrent.TimeUnit

/**
 * Uses only the documented Linux power_supply charge-control ABI.
 * No vendor-specific or guessed sysfs nodes are touched.
 */
object KernelChargeLimit {
    private const val NODE = "/sys/class/power_supply/battery/charge_control_end_threshold"
    private const val PREFS = "charge_guard"
    private const val KEY_ENABLED = "hardware_cutoff_enabled"
    private const val KEY_ORIGINAL = "hardware_cutoff_original"

    data class Result(val success: Boolean, val message: String)

    fun enable(context: Context, threshold: Int): Result {
        if (threshold !in 50..100) return Result(false, "Choose a limit from 50% to 100%.")
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val original = if (prefs.contains(KEY_ORIGINAL)) {
            prefs.getInt(KEY_ORIGINAL, -1)
        } else {
            readNode()?.toIntOrNull() ?: return Result(
                false,
                "Hardware cutoff unavailable: root access or the standard kernel charge-limit control is missing."
            )
        }
        if (original !in 0..100) return Result(false, "Could not read the current kernel charge limit.")

        val applied = writeAndRead(threshold)
        if (applied != threshold) {
            // If the driver rounded/rejected the value, return to the prior setting.
            val restored = writeAndRead(original)
            return Result(
                false,
                if (restored == original) "This firmware does not accept exactly $threshold%. Previous setting restored and verified."
                else "The requested limit was rejected and rollback could not be verified. Do not rely on hardware cutoff; check the phone's charging settings."
            )
        }

        prefs.edit()
            .putInt(KEY_ORIGINAL, original)
            .putBoolean(KEY_ENABLED, true)
            .apply()
        return Result(true, "Hardware charge limit active at $applied% (kernel read-back verified).")
    }

    fun update(context: Context, threshold: Int): Result {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ENABLED, false)) return Result(false, "Hardware cutoff is not enabled.")
        val original = prefs.getInt(KEY_ORIGINAL, -1)
        if (original !in 0..100) return Result(false, "Saved original limit is missing; cutoff was not changed.")

        val applied = writeAndRead(threshold)
        if (applied == threshold) return Result(true, "Hardware charge limit updated to $applied%.")

        val restored = writeAndRead(original)
        if (restored == original) {
            prefs.edit().remove(KEY_ORIGINAL).putBoolean(KEY_ENABLED, false).apply()
            return Result(false, "The driver rejected $threshold%. Original kernel setting restored and verified; hardware cutoff disabled.")
        }
        return Result(false, "The driver rejected $threshold%, and rollback could not be verified. Do not rely on hardware cutoff; check the phone's charging settings.")
    }

    fun disable(context: Context): Result {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val original = prefs.getInt(KEY_ORIGINAL, -1)
        if (original !in 0..100) {
            prefs.edit().putBoolean(KEY_ENABLED, false).apply()
            return Result(false, "No saved original kernel setting; no kernel value was changed.")
        }

        val restored = writeAndRead(original)
        if (restored != original) {
            return Result(false, "Could not verify restoration. Keep the charger disconnected and check the phone's battery settings.")
        }
        prefs.edit().remove(KEY_ORIGINAL).putBoolean(KEY_ENABLED, false).apply()
        return Result(true, "Original kernel charging limit restored ($restored%).")
    }

    private fun readNode(): String? = runRoot(
        "test -r '$NODE' || exit 21; cat '$NODE'"
    )?.trim()?.takeIf { it.matches(Regex("\\d{1,3}")) }

    private fun writeAndRead(value: Int): Int? {
        if (value !in 0..100) return null
        val output = runRoot(
            "test -w '$NODE' || exit 22; printf '%s\\n' '$value' > '$NODE' || exit 23; cat '$NODE'"
        )?.trim()
        return output?.toIntOrNull()?.takeIf { it in 0..100 }
    }

    private fun runRoot(script: String): String? {
        return try {
            val process = ProcessBuilder("su", "-c", script)
                .redirectErrorStream(true)
                .start()
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                null
            } else {
                val output = process.inputStream.bufferedReader().use { it.readText() }
                if (process.exitValue() == 0) output else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
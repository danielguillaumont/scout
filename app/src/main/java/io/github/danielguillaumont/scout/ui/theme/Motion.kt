package io.github.danielguillaumont.scout.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/** Motion timings from BRAND.md 10.5, in milliseconds. */
object Motion {
    const val SNIFF_MIN_MS = 500L
    const val POSE_MS = 250
    const val VERDICT_SLIDE_MS = 320
    const val FLAG_STAGGER_MS = 60
    const val CHIP_PRESS_MS = 120
    const val UNLOCK_MS = 450
    const val REDUCED_MS = 150

    /** True when the user turned off animations in system settings. */
    fun reduceMotion(context: Context): Boolean = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
}

/** Vibration patterns from BRAND.md section 4. */
enum class Haptic(val timings: LongArray, val amplitudes: IntArray) {
    SCAM(longArrayOf(0, 90, 110, 90), intArrayOf(0, 255, 0, 255)),
    CAREFUL(longArrayOf(0, 110), intArrayOf(0, 170)),
    CLEAR(longArrayOf(0, 30), intArrayOf(0, 80)),
    TICK(longArrayOf(0, 15), intArrayOf(0, 60)),
}

object Haptics {
    fun play(context: Context, haptic: Haptic) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        runCatching { vibrator.vibrate(VibrationEffect.createWaveform(haptic.timings, haptic.amplitudes, -1)) }
    }
}

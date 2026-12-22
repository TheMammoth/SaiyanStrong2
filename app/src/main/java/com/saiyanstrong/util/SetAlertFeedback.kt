package com.saiyanstrong.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Speed-loss alert: a short vibration and the rest timer's tick tone. Fails silently. */
class SetAlertFeedback @Inject constructor(
    @ApplicationContext private val context: Context,
    private val soundPlayer: RestTimerSoundPlayer,
) {
    fun alert() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 180), -1))
        }
        soundPlayer.playTick(enabled = true)
    }
}

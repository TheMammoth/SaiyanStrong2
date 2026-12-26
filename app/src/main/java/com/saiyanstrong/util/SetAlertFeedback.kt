package com.saiyanstrong.util

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

internal fun Context.vibrator(): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

/** Like an alarm: a notification doesn't vibrate on a silent phone, and an app in the background may not vibrate at all. Fails silently. */
internal fun Context.vibrateLikeAlarm(effect: VibrationEffect) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator()?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator()?.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }
}

/** Speed-loss alert: a short vibration and the rest timer's tick tone. Fails silently. */
class SetAlertFeedback @Inject constructor(
    @ApplicationContext private val context: Context,
    private val soundPlayer: RestTimerSoundPlayer,
) {
    fun alert() {
        runCatching {
            context.vibrator()?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 180), -1))
        }
        soundPlayer.playTick(enabled = true)
    }
}

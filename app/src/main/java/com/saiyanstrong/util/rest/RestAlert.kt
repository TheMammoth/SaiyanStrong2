package com.saiyanstrong.util.rest

import android.content.Context
import android.os.VibrationEffect
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.util.RestTimerSoundPlayer
import com.saiyanstrong.util.vibrateLikeAlarm
import com.saiyanstrong.util.vibrator
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** The sound and the vibration of the rest timer, each with its own switch in Settings. Fails silently. */
class RestAlert @Inject constructor(
    @ApplicationContext private val context: Context,
    private val soundPlayer: RestTimerSoundPlayer,
    private val userRepository: UserRepository
) {
    /** Three seconds before the end. */
    suspend fun tick() {
        if (!isCameraRecording) soundPlayer.playTick(userRepository.getRestTimerSoundsEnabled().first())
    }

    /** Returns when the bell is silent again. */
    suspend fun go() {
        if (isCameraRecording) return
        if (userRepository.getRestVibrationEnabled().first()) {
            context.vibrateLikeAlarm(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400, 200, 400), -1))
        }
        soundPlayer.playBell(userRepository.getRestTimerSoundsEnabled().first())
    }

    /** Before another sound: ends a bell that still rings and its vibration. */
    suspend fun stop() {
        soundPlayer.stopBell()
        runCatching { context.vibrator()?.cancel() }
    }

    companion object {
        /** Set by the camera screen: a vibration would shake the video, and a bell startles somebody in the middle of a lift. */
        @Volatile var isCameraRecording = false
    }
}

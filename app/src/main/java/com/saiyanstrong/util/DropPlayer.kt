package com.saiyanstrong.util

import android.content.Context
import android.os.VibrationEffect
import com.saiyanstrong.R
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.Drop
import com.saiyanstrong.util.rest.RestAlert
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A heavy bar hits the floor when a workout is finished, with one short vibration at the hit. It has its own switch in Settings. It
 * doesn't belong to a screen, so turning the phone doesn't stop it, and it never makes the screen wait. Fails silently.
 */
@Singleton
class DropPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val wavPlayer: WavPlayer,
    private val restAlert: RestAlert,
    private val userRepository: UserRepository
) {
    // Not the main thread: it's busy with the new page just when the bar hits the floor.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })
    private var playing: Job? = null

    fun play(drop: Drop) {
        playing = scope.launch {
            if (!userRepository.getDropSoundEnabled().first()) return@launch
            restAlert.stop()
            val sound = when (drop) {
                Drop.PR -> R.raw.drop_pr
                Drop.WORKOUT -> R.raw.drop_workout
            }
            val hitMs = when (drop) {
                Drop.PR -> PR_HIT_MS
                Drop.WORKOUT -> 0
            }
            wavPlayer.play(context.wavSound(sound), fadeOutMs = FADE_OUT_MS, hitMs = hitMs) {
                context.vibrateLikeAlarm(VibrationEffect.createOneShot(HIT_VIBRATION_MS, STRONGEST))
            }
        }
    }

    /** Also takes away a vibration that hasn't come yet. */
    fun fadeOut() {
        playing?.cancel()
    }

    private companion object {
        /** The bar falls first. */
        const val PR_HIT_MS = 900L
        const val FADE_OUT_MS = 200L
        const val HIT_VIBRATION_MS = 120L
        const val STRONGEST = 255
    }
}

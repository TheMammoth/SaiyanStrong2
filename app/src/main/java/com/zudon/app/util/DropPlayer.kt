package com.zudon.app.util

import android.content.Context
import android.os.VibrationEffect
import androidx.annotation.RawRes
import com.zudon.app.R
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.Drop
import com.zudon.app.domain.util.PLATE_SOUND_HIT_MS
import com.zudon.app.domain.util.hitOf
import com.zudon.app.util.rest.RestAlert
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A heavy bar hits the floor when a workout is finished, and the new body when a level is reached, with one short vibration at the hit. It has its own switch in Settings. It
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

    /**
     * The new body of [stage] lands, with the same switch. It gets ready at once and starts when [awaitLanding] returns; a drop that
     * still plays fades out first.
     */
    fun playLevel(stage: ZudonStage, awaitLanding: suspend () -> Unit) {
        val before = playing
        playing = scope.launch {
            before?.cancelAndJoin()
            if (!userRepository.getDropSoundEnabled().first()) return@launch
            restAlert.stop()
            val sound = context.wavSound(levelSound(stage))
            val hit = hitOf(stage)
            awaitLanding()
            wavPlayer.play(sound, fadeOutMs = FADE_OUT_MS) {
                context.vibrateLikeAlarm(VibrationEffect.createOneShot(hit.vibrationMs, hit.vibrationStrength))
            }
        }
    }

    /**
     * The plates of a new rank, with the same switch: gets ready at once and starts when [awaitStart] returns. Never over the bar that
     * falls: that fades out first.
     */
    fun playRank(awaitStart: suspend () -> Unit) {
        val before = playing
        playing = scope.launch {
            before?.cancelAndJoin()
            if (!userRepository.getDropSoundEnabled().first()) return@launch
            restAlert.stop()
            val sound = context.wavSound(R.raw.plate_on)
            awaitStart()
            wavPlayer.play(sound, fadeOutMs = FADE_OUT_MS, hitMs = PLATE_SOUND_HIT_MS) {
                context.vibrateLikeAlarm(VibrationEffect.createOneShot(PLATE_VIBRATION_MS, PLATE_VIBRATION_STRENGTH))
            }
        }
    }

    /** Returns when what plays now is over; at once when it's silent. */
    suspend fun awaitSilence() {
        playing?.join()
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
        const val PLATE_VIBRATION_MS = 40L
        const val PLATE_VIBRATION_STRENGTH = 140
    }
}

/** The sound of one panel of a new rank: [getReady] when it starts to move, [start] when the sound has to come. Both safe to call again. */
class RankSound(private val dropPlayer: DropPlayer) {
    private var begun: CompletableDeferred<Unit>? = null

    fun getReady() {
        val begin = CompletableDeferred<Unit>()
        begun = begin
        dropPlayer.playRank { begin.await() }
    }

    fun start() {
        begun?.complete(Unit)
    }
}

/** Each one is lower, louder and longer than the one before. Nobody gets to Human. */
@RawRes
internal fun levelSound(stage: ZudonStage): Int = when (stage) {
    ZudonStage.HUMAN, ZudonStage.PEAK_HUMAN -> R.raw.level_hit_2
    ZudonStage.ENHANCED_HUMAN -> R.raw.level_hit_3
    ZudonStage.SUPERHUMAN -> R.raw.level_hit_4
    ZudonStage.TITAN -> R.raw.level_hit_5
    ZudonStage.MYTHIC -> R.raw.level_hit_6
    ZudonStage.PLANETARY -> R.raw.level_hit_7
    ZudonStage.COSMIC -> R.raw.level_hit_8
}

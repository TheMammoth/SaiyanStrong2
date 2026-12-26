package com.saiyanstrong.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import com.saiyanstrong.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job

/**
 * The sounds of the rest timer: a tick, and a ring bell that rings twice (licence: `docs/licences/MIT-BoxingClock.txt`). Both follow
 * the media volume, so a phone with its media muted stays silent.
 */
@Singleton
class RestTimerSoundPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val wavPlayer: WavPlayer
) {
    private val bell: WavSound by lazy { context.wavSound(R.raw.rest_bell) }
    @Volatile private var ringing: Job? = null

    fun playTick(enabled: Boolean) {
        if (!enabled) return
        runCatching {
            ToneGenerator(AudioManager.STREAM_MUSIC, TICK_VOLUME).apply {
                startTone(ToneGenerator.TONE_PROP_BEEP2, TICK_DURATION_MS)
            }
        }
        runCatching { bell } // read now, so it starts at once at the end of the rest
    }

    /** Returns when the bell is silent again. Other music gets quieter meanwhile. */
    suspend fun playBell(enabled: Boolean) {
        if (!enabled) return
        ringing = currentCoroutineContext().job
        wavPlayer.play(runCatching { bell }.getOrNull() ?: return)
    }

    /** Returns when the bell is silent. */
    suspend fun stopBell() {
        ringing?.cancelAndJoin()
    }

    private companion object {
        const val TICK_VOLUME = 90
        const val TICK_DURATION_MS = 120
    }
}

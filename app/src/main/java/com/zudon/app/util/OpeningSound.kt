package com.zudon.app.util

import android.content.Context
import android.media.AudioManager
import android.os.VibrationEffect
import com.zudon.app.R
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.OpeningTimes
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.repository.UserRepository
import com.zudon.app.domain.util.OpeningTiming
import com.zudon.app.util.rest.RestAlert
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The sound of the opening of a recap: turning pages, then the drop with one vibration at the hit. Both are one sound, so the hit can't
 * come early or late. It has its own switch in Settings; off = no vibration either.
 */
class OpeningSound @Inject constructor(
    @ApplicationContext private val context: Context,
    private val wavPlayer: WavPlayer,
    private val restAlert: RestAlert,
    private val userRepository: UserRepository
) {
    private val isInCall: Boolean
        get() = (context.getSystemService(AudioManager::class.java)?.mode ?: AudioManager.MODE_NORMAL) != AudioManager.MODE_NORMAL

    /** null = switched off, or the user is on the phone. */
    internal suspend fun prepare(plan: OpeningPlan): WavSound? {
        if (isInCall || !userRepository.getOpeningSoundEnabled().first()) return null
        return withContext(Dispatchers.IO) { runCatching { mixed(plan) }.getOrNull() }
    }

    /** The same sound for a video. The switch and a call are only about the speaker of this phone, so they don't count. */
    internal suspend fun forVideo(plan: OpeningPlan): WavSound = withContext(Dispatchers.IO) { mixed(plan) }

    private fun mixed(plan: OpeningPlan): WavSound = mixOpening(
        plan.kind, plan.times,
        pages = context.wavSound(if (plan.kind == RecapKind.WEEK) R.raw.flips_week else R.raw.flips_month),
        drop = context.wavSound(if (plan.times.record != null) R.raw.drop_pr else R.raw.drop_workout)
    )

    /** Returns when it's silent again; cancelled, it fades out. [onHeard]: this second of it comes out of the speaker now. */
    internal suspend fun play(sound: WavSound, hitSec: Float, onHeard: (Float) -> Unit) = coroutineScope {
        restAlert.stop()
        wavPlayer.play(sound, fadeOutMs = FADE_OUT_MS, hitMs = SYNC_MS) {
            onHeard(SYNC_MS / 1_000f)
            launch {
                delay((hitSec * 1_000).toLong() - SYNC_MS)
                context.vibrateLikeAlarm(VibrationEffect.createOneShot(HIT_VIBRATION_MS, STRONGEST))
            }
        }
    }

    /** Returns when the phone rings. */
    suspend fun awaitCall() {
        while (!isInCall) delay(CALL_POLL_MS)
    }

    private companion object {
        /** Before the first page turns, and late enough for [WavPlayer] to know what is in the speaker. */
        const val SYNC_MS = 450L
        const val FADE_OUT_MS = 200L
        const val HIT_VIBRATION_MS = 120L
        const val STRONGEST = 255
        const val CALL_POLL_MS = 200L
    }
}

/** In drop_pr the bar falls first. */
internal const val PR_HIT_SEC = 0.9f
/** From the time of the red page until its sound is over. */
private const val RED_PAGE_SOUND_SEC = 0.145f

/** The whole sound of an opening, with the hit of [drop] exactly at [OpeningTimes.hit]. */
internal fun mixOpening(kind: RecapKind, times: OpeningTimes, pages: WavSound, drop: WavSound): WavSound {
    val hasRecord = times.record != null
    val full = OpeningTiming.of(kind, hasRecord = true)
    // Without a PR the page sound of the red page starts the wall, and the pause after it is left out.
    val cut = full.record?.takeIf { !hasRecord }?.let { it + RED_PAGE_SOUND_SEC to full.wall + RED_PAGE_SOUND_SEC }
    return mixOpening(pages, cut, drop, dropAtSec = times.hit - if (hasRecord) PR_HIT_SEC else 0f)
}

/** [pages] without the part [cutSec] (from, to), and [drop] on top of it from [dropAtSec] on. Both have the same sample rate. */
internal fun mixOpening(pages: WavSound, cutSec: Pair<Float, Float>?, drop: WavSound, dropAtSec: Float): WavSound {
    val rate = pages.sampleRate
    val pageSamples = pages.size / 2
    val cutFrom = cutSec?.let { (it.first * rate).roundToInt().coerceAtMost(pageSamples) } ?: pageSamples
    val cutTo = cutSec?.let { (it.second * rate).roundToInt().coerceIn(cutFrom, pageSamples) } ?: pageSamples
    val dropAt = (dropAtSec * rate).roundToInt()
    val fade = rate * CUT_FADE_MS / 1_000
    val count = maxOf(cutFrom + pageSamples - cutTo, dropAt + drop.size / 2)
    val bytes = ByteArray(count * 2)
    for (index in 0 until count) {
        val from = if (index < cutFrom) index else index - cutFrom + cutTo
        // Quiet at the cut, or it clicks.
        val volume = if (cutSec == null) 1f else (kotlin.math.abs(index - cutFrom).toFloat() / fade).coerceAtMost(1f)
        val page = if (from < pageSamples) (pages.sample(from) * volume).toInt() else 0
        val dropped = if (index >= dropAt && index - dropAt < drop.size / 2) drop.sample(index - dropAt) else 0
        val sum = (page + dropped).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        bytes[index * 2] = sum.toByte()
        bytes[index * 2 + 1] = (sum shr 8).toByte()
    }
    return WavSound(bytes, 0, bytes.size, rate)
}

private const val CUT_FADE_MS = 5

private fun WavSound.sample(index: Int): Int = (file[start + index * 2].toInt() and 0xFF) or (file[start + index * 2 + 1].toInt() shl 8)

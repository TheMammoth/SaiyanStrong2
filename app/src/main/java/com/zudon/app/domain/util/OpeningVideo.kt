package com.zudon.app.domain.util

import com.zudon.app.domain.model.OpeningTimes
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The opening of a recap as a video: the opening, a short soft change, and the share picture of the recap. Pure. */
object OpeningVideo {
    const val WIDTH_PX = 1080
    const val HEIGHT_PX = 1920
    const val FRAMES_PER_SECOND = 30
    /** The longest one, a month with a PR, is about 16 s: 12 MB, so there's room up to 15 when the phone writes more than it's told. */
    const val BITS_PER_SECOND = 6_000_000
    private const val LAST_PICTURE_SEC = 2f
    private const val CHANGE_SEC = 0.25f

    /** Whole frames, so picture and sound can be exactly as long as each other. */
    fun frames(times: OpeningTimes): Int = ceil((times.end + LAST_PICTURE_SEC) * FRAMES_PER_SECOND).toInt()

    fun durationUs(times: OpeningTimes): Long = frames(times) * 1_000_000L / FRAMES_PER_SECOND

    /** How long the sound is. */
    fun samples(times: OpeningTimes, sampleRate: Int): Int = (frames(times).toLong() * sampleRate / FRAMES_PER_SECOND).toInt()

    /** For "About 11 seconds". */
    fun roundSeconds(times: OpeningTimes): Int = (frames(times) / FRAMES_PER_SECOND.toFloat()).roundToInt()

    /** How much of the last picture is there: 0 = only the opening, 1 = only the last picture. */
    fun lastPictureShare(times: OpeningTimes, seconds: Float): Float = ((seconds - times.end) / CHANGE_SEC).coerceIn(0f, 1f)
}

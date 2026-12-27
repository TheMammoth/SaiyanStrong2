package com.zudon.app.domain.util

import com.zudon.app.domain.model.OpeningTimes
import com.zudon.app.domain.model.RecapKind

/** When everything happens, from docs/opening/times.json. The page sounds are made for exactly these times. */
object OpeningTiming {
    private val week = OpeningTimes(
        flips = listOf(0.85f, 1.19f, 1.5f, 1.783f, 2.04f, 2.275f, 2.489f, 2.685f, 2.863f, 3.025f, 3.173f, 3.308f, 3.431f, 3.543f, 3.645f, 3.739f),
        record = 3.824f, wall = 4.424f, morph = 5.274f, hit = 6.224f, end = 9.124f
    )
    private val month = OpeningTimes(
        flips = listOf(
            1.0f, 1.36f, 1.704f, 2.033f, 2.348f, 2.649f, 2.937f, 3.212f, 3.475f, 3.726f, 3.967f, 4.197f, 4.417f, 4.627f, 4.828f, 5.02f, 5.204f, 5.38f,
            5.548f, 5.709f, 5.862f, 6.009f, 6.15f, 6.284f, 6.412f, 6.535f, 6.652f, 6.765f, 6.872f, 6.975f, 7.073f, 7.167f, 7.256f, 7.342f, 7.424f, 7.503f
        ),
        record = 7.578f, wall = 8.278f, morph = 9.628f, hit = 10.728f, end = 13.928f
    )

    /** Without a PR the wall starts when the red page would come, and all the rest comes earlier too. */
    fun of(kind: RecapKind, hasRecord: Boolean): OpeningTimes {
        val full = when (kind) {
            RecapKind.WEEK -> week
            RecapKind.MONTH -> month
        }
        val recordAt = full.record
        if (hasRecord || recordAt == null) return full
        val earlier = full.wall - recordAt
        return full.copy(record = null, wall = recordAt, morph = full.morph - earlier, hit = full.hit - earlier, end = full.end - earlier)
    }
}

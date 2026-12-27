package com.zudon.app.domain.util

import kotlin.math.floor
import kotlin.math.sin

/** The look of a moving panel, from `frame()` in docs/moving_man/preview.html, in units of [VIEW]. Change it here. */
object MotionSizes {
    /** Width and height of the whole picture; the panel is smaller, so head, feet and plates can go over its frame. */
    const val VIEW = 480f
    /** The corners of the panel, from the top left clockwise. */
    val PANEL = listOf(16f to 52f, 466f to 40f, 462f to 436f, 12f to 428f)
    const val FRAME_LINE = 7f
    /** The edge around the man: his picture this far away in so many directions. */
    const val EDGE = 5f
    const val EDGE_COPIES = 12
    /** The widest or highest side of a still man, so he is as big as the moving one. */
    const val STILL_MAN = 457f
    /** Red and green of a frame go up to here. */
    const val FULL_TONE = 224f

    const val SPEED_LINES = 78
    /** Where the lines begin, from their middle, and how much closer they come with full force. */
    const val LINES_START = 250f
    const val LINES_CLOSER = 105f
    const val LINES_END = 620f

    /** Streaks behind a plate: how many to each side of its middle, and how many frames back they show. */
    const val STREAKS = 3
    const val STREAK_FRAMES = 7
    const val STREAK_FRAMES_CYCLE = 2
    const val STREAK_LEAST = 8f

    /** At the hit: shake to the side and up, and how much bigger he gets. */
    const val SHAKE_X = 9f
    const val SHAKE_Y = 11f
    const val ZOOM = 0.045f

    const val SPLINTERS = 9
    const val SPLINTER_SECONDS = 0.45f
    const val SPLINTER_WIDTH = 4.5f

    const val WORD_SIZE = 84f
    /** For more than two signs. */
    const val LONG_WORD_SIZE = 64f
    const val WORD_OUTER_LINE = 16f
    const val WORD_LINE = 9f
    const val WORD_TILT = 0.09f

    /** Always the same number between 0 and 1 for the same [key]. */
    fun chance(key: Int): Float {
        val value = sin(key * 127.1 + 311.7) * 43758.5453
        return (value - floor(value)).toFloat()
    }
}

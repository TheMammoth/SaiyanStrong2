package com.zudon.app.presentation.components

/** All numbers of the hand-drawn boxes and their ink, in dp. The look is changed only here (`docs/wet_ink_spec.md`). */
object InkSizes {
    // ── The box ──
    /** How far a corner may stand inwards: boxes wider than 200, from 90, and below that. */
    const val CORNER_WIDE = 6.4f
    const val CORNER_MIDDLE = 4.8f
    const val CORNER_NARROW = 3.2f
    /** … and never more than this part of the short side. */
    const val CORNER_SHARE = 1f / 7f
    /** How far a side bends, less for a side shorter than [FULL_BEND_LENGTH] and a box lower than [FULL_BEND_HEIGHT]. */
    const val BEND = 3.4f
    /** Every side bends at least this part of its limit, so none is straight. */
    const val LEAST_BEND = 0.35f
    const val FULL_BEND_LENGTH = 110f
    const val FULL_BEND_HEIGHT = 62f
    const val WOBBLE = 1.1f
    /** The line of a side, as a part of the normal line. */
    const val THINNEST = 0.75f
    const val THICKEST = 1.45f
    /** How much thicker one end of a side is than its middle. */
    const val TILT = 0.15f
    /** How much the thickness changes along a side. */
    const val VARY = 0.4f
    /** The line is never thicker than this part of the short side. */
    const val LINE_SHARE = 1f / 6f
    /** Outside the bounds, and inside them (small boxes: a part of the short side). */
    const val MAX_OUT = 2f
    const val MAX_IN = 12f
    const val MAX_IN_SHARE = 1f / 5f
    const val POINT_EVERY = 5f
    const val MOST_POINTS = 64

    // ── The ink ──
    /** A box is WET when it's wider and higher than this. Lower than [CLEAN_BELOW] = never any ink. */
    const val WET_FROM_WIDTH = 140f
    const val WET_FROM_HEIGHT = 38f
    const val CLEAN_BELOW = 34f
    /** How far ink goes outside the box. */
    const val STREAK = 12f
    const val STREAK_SPILLED = 20f
    const val DRIP = 10f
    const val DRIP_SPILLED = 16f
    /** With less room than this there are no drips and splashes, only the streaks that fit. */
    const val LEAST_ROOM = 4f
    /** How far back the thick end begins. */
    const val THICK_END = 95f
    const val THICK_END_LITTLE = 30f
    const val DRY_LINES = 4
    const val DRY_LINE_WIDTH = 0.7f
}

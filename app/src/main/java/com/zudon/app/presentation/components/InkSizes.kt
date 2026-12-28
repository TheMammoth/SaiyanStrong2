package com.zudon.app.presentation.components

/** All numbers of the hand-cut boxes and their brush, in dp. The look is changed only here (`docs/calm_boxes_spec.md`). */
object InkSizes {
    // ── The box ──
    /** How far a corner may stand inwards: boxes wider than 200, from 90, and below that. */
    const val CORNER_WIDE = 7f
    const val CORNER_MIDDLE = 5f
    const val CORNER_NARROW = 3.5f
    /** … and never more than this part of the short side. */
    const val CORNER_SHARE = 1f / 6f
    /** The parts of that for the corner far inwards, the one across from it, and the other two. */
    val FAR_CORNER = 0.8f..1f
    val CORNER_ACROSS = 0.3f..0.65f
    val OTHER_CORNERS = 0.05f..0.3f
    /** The two ends of a line, times the normal line. */
    val THIN_END = 0.55f..0.8f
    val THICK_END = 1.35f..1.7f
    const val THICKEST = 1.7f
    /** The normal line is never thicker than this part of the short side. */
    const val LINE_SHARE = 1f / 7f
    /** Corner and line together, inside the bounds (small boxes: a part of the short side). Nothing goes outside. */
    const val MAX_IN = 12f
    const val MAX_IN_SHARE = 0.3f
    /** Kept free of [MAX_IN], because the sides aren't level. */
    const val SPARE = 0.5f

    // ── The brush ──
    /** A box is WET when it's wider and higher than this. Lower than [CLEAN_BELOW] = never any ink. */
    const val WET_FROM_WIDTH = 140f
    const val WET_FROM_HEIGHT = 38f
    const val CLEAN_BELOW = 34f
    /** How many hairs shoot past the corner, and how far at most. SECOND = the second corner of SPILLED. */
    const val HAIRS_WET = 5
    const val HAIRS_FEW = 3
    const val HAIR_WET = 11f
    const val HAIR_SECOND = 6f
    const val HAIR_LITTLE = 4.5f
    /** How far before the corner a hair begins. */
    const val HAIR_BACK = 3f
    const val DOTS = 2
    /** With less room than this there are no dots, only the hairs that fit. */
    const val LEAST_ROOM = 4f
    const val DRY_LINES = 3
    const val DRY_LINE_WIDTH = 0.7f
    /** A dry line is never longer than this part of its side. */
    const val DRY_LINE_SHARE = 0.3f
}

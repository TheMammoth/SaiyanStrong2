package com.zudon.app.presentation.components

import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage

// Where the picture of a level goes: `place()` of docs/new_levels/preview.html. Pure.

/** A picture of `assets/levels` is this many units wide and high, and this many pixels. */
private const val PICTURE_UNITS = 256f
private const val PICTURE_PX = 1536
/** His feet, from the top of the picture. x = 0 is its middle. */
private const val FEET = 250f

/** The part of the lifter that has to be seen, in units: x from his middle, y from his feet, up is negative. */
enum class LevelView(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    /** All of him with the bar, standing at the bottom. */
    WHOLE(-114f, -228f, 114f, 4f),
    /** From the bar down to his hips, starting at the top. */
    CLOSE(-74f, -213f, 74f, -70f),
    /** The whole bar with all its plates, starting at the top. */
    BAR(-114f, -228f, 114f, -128f)
}

/** The square picture: its left top corner and its [size]. */
internal data class LevelPlace(val left: Float, val top: Float, val size: Float) {
    val unit: Float get() = size / PICTURE_UNITS
    /** A place in the picture, given in units, in the box. */
    fun x(units: Float): Float = left + (PICTURE_UNITS / 2 + units) * unit
    fun y(units: Float): Float = top + (FEET + units) * unit
}

/** As big as fits in a box of [width] × [height] with [room] on every side. */
internal fun LevelView.place(width: Float, height: Float, room: Float): LevelPlace {
    val scale = minOf((width - 2 * room) / (right - left), (height - 2 * room) / (bottom - top))
    val pictureTop = when (this) {
        LevelView.WHOLE -> height - room - (bottom + FEET) * scale
        LevelView.CLOSE, LevelView.BAR -> room - (top + FEET) * scale
    }
    return LevelPlace(width / 2 - PICTURE_UNITS / 2 * scale, pictureTop, PICTURE_UNITS * scale)
}

/** The first three levels are ink on paper, so they follow the edition; the others look the same in both. */
internal val ZudonStage.hasTwoEditions: Boolean get() = this <= ZudonStage.ENHANCED_HUMAN

/** The file in the assets. */
internal fun levelFile(rank: Rank, isNight: Boolean): String {
    val number = if (rank.number == 1) "" else "_${rank.number}"
    val edition = if (!rank.stage.hasTwoEditions) "" else if (isNight) "_night" else "_day"
    return "levels/${rank.stage.name.lowercase()}$number$edition.webp"
}

/** Every how many-th pixel is loaded: as few as possible, but never less than it's drawn with. */
internal fun levelSampleSize(drawnPx: Float): Int {
    var sample = 1
    while (PICTURE_PX / (sample * 2) >= drawnPx && sample < 64) sample *= 2
    return sample
}

package com.zudon.app.domain.model

import kotlinx.serialization.Serializable

/** assets/biomechanics/turned.json: the two presses of Body mechanics from 45 degrees (docs/turned_man_spec.md). Made by scripts/side_man/turn.py. */
@Serializable
data class TurnedMen(
    /** Width and height of a frame, and the unit of all places. */
    val size: Int,
    /** Frames in a row of the picture. */
    val columns: Int,
    val frames: Int,
    val lifts: Map<LiftType, TurnedLift>
) {
    /** Everything the painter needs is there. */
    fun isWhole(lift: LiftType): Boolean {
        val turned = lifts[lift] ?: return false
        return size > 0 && columns > 0 && frames > 0 && turned.points.size == frames && turned.points.all { it.size == 3 && it.all(::isPlace) } &&
            turned.straight.size == 2 && turned.straight.all(::isPlace)
    }

    private fun isPlace(place: List<Float>) = place.size == 2
}

@Serializable
data class TurnedLift(
    /** The picture with all frames, next to turned.json. */
    val file: String,
    /** Per frame: the middle of the bar, the floor under it, the near end of the bar, each x, y. */
    val points: List<List<List<Float>>>,
    /** From where to where a line goes straight up, to compare with the way of the bar. */
    val straight: List<List<Float>>
)

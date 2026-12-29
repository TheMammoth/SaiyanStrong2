package com.zudon.app.domain.model

/**
 * What sets the scale of a video and what is followed in it. PLATE: the biggest plate gives both. DIP (from the side) and PULL_UP
 * (from behind; chin-ups too): his arm is the ruler and his belt is followed (docs/body_points_spec.md).
 */
enum class FilmKind {
    PLATE, DIP, PULL_UP;

    val isBody: Boolean get() = this != PLATE
}

/** A tap on the still picture, in video px. */
data class BodyPoint(val xPx: Double, val yPx: Double)

/** The arm gave the scale of a track, and not a plate. The same for every frame of it. */
data class ArmRuler(
    /** Shoulder to bar, for dips shoulder to wrist, as confirmed for this video. (Dips up to v0.167.0: to the bar too.) */
    val armCm: Double,
    /** The weight that moves: only for power. The logged weight stays what it is. */
    val powerKg: Double
)

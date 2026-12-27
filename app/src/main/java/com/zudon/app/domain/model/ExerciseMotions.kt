package com.zudon.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** assets/exercise_motion.json: how the exercises move. The pictures are in assets/exercise_motion, made by scripts/exercise_art. */
@Serializable
data class ExerciseMotions(
    /** Width and height of a frame, and the unit of all places. */
    val size: Int,
    /** Frames in a row of the picture. */
    val columns: Int,
    /** By the name of the drawing, see [ExerciseDrawings.exercises]. */
    val motions: Map<String, ExerciseMotion>
)

@Serializable
data class ExerciseMotion(
    val kind: MotionKind,
    val frames: Int,
    /** Only [MotionKind.CYCLE]: one whole round. */
    val seconds: Float? = null,
    /** Only some [MotionKind.CYCLE]: the frame of the hit. */
    val hit: Int? = null,
    /** Per frame the plates as x, y, radius. */
    val weights: List<List<List<Float>>>? = null,
    /** The sound word, and its middle as x, y. */
    val word: String? = null,
    val wordAt: List<Float>? = null
)

@Serializable
enum class MotionKind {
    /** From the floor: explosive up, and the plates land. */
    @SerialName("floor") FLOOR,
    /** Slowly down, explosive up. */
    @SerialName("drive") DRIVE,
    /** Explosive up, slowly down. */
    @SerialName("press") PRESS,
    /** One round after the other. */
    @SerialName("cycle") CYCLE,
    /** Slow and even, without a hit. */
    @SerialName("calm") CALM
}

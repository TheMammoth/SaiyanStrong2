package com.zudon.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** assets/exercise_drawings.json. Units: 240 wide (x from -120), 255 high (y from -250), the floor at 0. */
@Serializable
data class ExerciseDrawings(
    val drawings: Map<String, ExerciseDrawing>,
    /** Exercise id → name of its drawing. */
    val exercises: Map<Int, String>
) {
    /** Null = an exercise without its own drawing. */
    fun of(exerciseId: Int): ExerciseDrawing? = exercises[exerciseId]?.let(drawings::get)
}

@Serializable
data class ExerciseDrawing(
    /** The picture for places with room for only one. */
    val main: DrawingSide,
    val start: List<DrawingLayer>,
    val finish: List<DrawingLayer>,
    /** For small dark tiles: the angle where you know the exercise best, with thicker lines. */
    val tile: List<DrawingLayer>
)

@Serializable
enum class DrawingSide {
    @SerialName("start") START,
    @SerialName("finish") FINISH
}

/** One part of a drawing. The layers go from back to front and are never merged: the line between them would be lost. */
@Serializable
data class DrawingLayer(
    val tone: DrawingTone,
    /** SVG path data, filled. */
    val path: String,
    /** Circles as x, y, radius: the lines on a plate. */
    val rings: List<List<Float>> = emptyList(),
    /** Filled circles as x, y, radius. */
    val dots: List<List<Float>> = emptyList()
)

@Serializable
enum class DrawingTone {
    /** The lifter and the weights. */
    @SerialName("body") BODY,
    /** Benches, machines, cables. */
    @SerialName("machine") MACHINE,
    /** A helping muscle. Like [MUSCLE] it lies on the body and has no line around it. */
    @SerialName("helper") HELPER,
    /** The main muscle of the exercise. */
    @SerialName("muscle") MUSCLE;

    /** Red or light red on the body. It isn't drawn on red and not in a sketch. */
    val isOnBody: Boolean get() = this == HELPER || this == MUSCLE
}

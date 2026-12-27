package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType

/** The body height of the man in the drawings of the exercises. */
const val DRAWING_HEIGHT_CM = 183.0

/** A man who does the exercise on its page. [boxUnder] = where his hip is when he sits on the box. */
class MovingModel(val motion: BodyMotion, val stillProgress: Float, val boxUnder: SidePoint? = null)

private val SideSquat by lazy {
    MovingModel(buildMotion(BuildLengths.proportional(DRAWING_HEIGHT_CM), LiftType.SQUAT), RepTiming.stillProgress(LiftType.SQUAT))
}
private val SideBoxSquat by lazy {
    MovingModel(SideSquat.motion, SideSquat.stillProgress, boxUnder = SideSquat.motion.manAt?.invoke(0.5f)?.hip)
}

/**
 * The moving model of an exercise. Null = it has none, and its page shows the two pictures of `exercise_drawings.json`.
 * To let another exercise move, give it a model here.
 */
fun movingModelOf(exerciseId: Int?): MovingModel? = when (exerciseId) {
    1, 19, 117 -> SideSquat // Squat (Barbell), Smith Machine Squat, Pause Squat
    116 -> SideBoxSquat
    else -> null
}

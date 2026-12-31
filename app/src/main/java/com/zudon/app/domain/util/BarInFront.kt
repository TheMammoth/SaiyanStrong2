package com.zudon.app.domain.util

/**
 * The lifts done standing with the bar in front of the body, so that "to your body" and "away from you" mean something in a
 * video from the side. Not here: the bar lies on the back or the shoulders (squats), he lies down (bench) or stands inside
 * or over the bar, or the belt is followed (pull-ups, dips).
 */
private val BAR_IN_FRONT = setOf(
    2, 25, 26, 28, 37, 38, 39, 40, // deadlifts: normal, Romanian, sumo, stiff-leg, deficit, rack pull, snatch grip, block pull
    4, 58, 136, // overhead press, push press, Smith machine shoulder press
    63, 78, 124, // upright row, Pendlay row, shrug
    86, 94, 131, 133, // curls
)

fun isBarInFront(exerciseId: Int): Boolean = exerciseId in BAR_IN_FRONT

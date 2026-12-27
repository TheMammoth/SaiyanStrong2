package com.zudon.app.domain.model

/** The power of one workout. */
data class WorkoutPower(val dateMs: Long, val power: Int)

/** Everything the page with all levels shows, worked out from the workouts. */
data class LevelProgress(
    val power: PowerLevel,
    /** The day of the workout that reached a level; without the levels to come, and empty without a workout. */
    val reachedMs: Map<ZudonStage, Long>,
    /** Average power per week; null when there were too few workouts lately. */
    val powerPerWeek: Double?
)

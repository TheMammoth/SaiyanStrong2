package com.zudon.app.domain.util

import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.WorkoutPower
import com.zudon.app.domain.model.ZudonStage
import java.time.ZoneId
import kotlin.math.roundToInt

/** When the levels were reached, and how fast it goes on. Nothing of it is saved. */
object LevelHistory {
    private const val PACE_WEEKS = 4
    private const val MIN_ACTIVE_WEEKS = 2
    /** Two years: longer says nothing. */
    private const val MAX_WEEKS = 104

    /** The date of the workout with which the sum came to each level; the first level with the first workout. */
    fun reachedMs(workouts: List<WorkoutPower>): Map<ZudonStage, Long> {
        val reached = LinkedHashMap<ZudonStage, Long>()
        var total = 0
        workouts.sortedBy { it.dateMs }.forEach { workout ->
            total += workout.power
            ZudonStage.entries.filter { it.threshold <= total }.forEach { reached.getOrPut(it) { workout.dateMs } }
        }
        return reached
    }

    /** Average power of the last 4 finished weeks, weeks without a workout as 0. Null with workouts in fewer than 2 of them. */
    fun powerPerWeek(workouts: List<WorkoutPower>, nowMs: Long, zone: ZoneId): Double? {
        val weeks = RecapCalculator.finishedPeriods(RecapKind.WEEK, nowMs, zone, count = PACE_WEEKS)
            .map { week -> workouts.filter { it.dateMs >= week.startMs && it.dateMs < week.endMs } }
        if (weeks.count { it.isNotEmpty() } < MIN_ACTIVE_WEEKS) return null
        return weeks.sumOf { week -> week.sumOf { it.power } } / PACE_WEEKS.toDouble()
    }

    /** "about 10 weeks at your pace"; null when it can't be said or takes more than two years. */
    fun timeLeft(powerLeft: Int, powerPerWeek: Double?): String? {
        if (powerPerWeek == null || powerPerWeek <= 0.0) return null
        val weeks = powerLeft / powerPerWeek
        return when {
            weeks > MAX_WEEKS -> null
            weeks < 1 -> "less than a week at your pace"
            weeks.roundToInt() == 1 -> "about 1 week at your pace"
            else -> "about ${weeks.roundToInt()} weeks at your pace"
        }
    }
}

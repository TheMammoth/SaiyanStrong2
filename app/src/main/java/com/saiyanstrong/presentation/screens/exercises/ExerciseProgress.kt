package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.domain.model.ExerciseSetHistory
import com.saiyanstrong.domain.model.SetType

/** The numbers that the exercise page and the sheet in a workout both show. */
internal data class ExerciseProgress(val bestE1RmKg: Double = 0.0, val bestWeightKg: Double = 0.0, val e1RmChart: List<ChartPoint> = emptyList())

/** [estimate] = 1RM from kg and reps. */
internal fun progressOf(history: List<ExerciseSetHistory>, estimate: (Double, Int) -> Double): ExerciseProgress {
    if (history.isEmpty()) return ExerciseProgress()
    val e1RmChart = history.groupBy { it.sessionId }.values
        .map { sets -> ChartPoint(sets.first().dateMs, sets.maxOf { estimate(it.weightKg, it.reps) }) }
        .sortedBy { it.dateMs }
    return ExerciseProgress(e1RmChart.maxOf { it.value }, history.maxOf { it.weightKg }, e1RmChart)
}

/** Sets with the same kg and reps, [count] of them. */
internal data class EqualSets(val weightKg: Double, val reps: Int, val count: Int)

/** An earlier workout with the exercise. */
internal data class EarlierTime(val dateMs: Long, val sets: List<EqualSets>)

/** The last [count] workouts with the exercise, the newest first, without warm-ups. Equal sets are one entry, in the order they were done. */
internal fun lastTimes(history: List<ExerciseSetHistory>, count: Int = 3): List<EarlierTime> = history
    .filter { it.setType != SetType.WARMUP }
    .groupBy { it.sessionId }.values
    .sortedByDescending { it.first().dateMs }
    .take(count)
    .map { sets ->
        EarlierTime(sets.first().dateMs, sets.groupBy { it.weightKg to it.reps }.map { (set, equal) -> EqualSets(set.first, set.second, equal.size) })
    }

/** The heaviest set for every number of reps, without warm-ups. */
internal fun repRecordsOf(history: List<ExerciseSetHistory>, estimate: (Double, Int) -> Double): List<RepMaxRecord> = history
    .filter { it.setType != SetType.WARMUP && it.reps > 0 }
    .groupBy { it.reps }.toSortedMap()
    .map { (reps, sets) ->
        val best = sets.maxBy { it.weightKg }
        RepMaxRecord(reps, best.weightKg, best.dateMs, estimate(best.weightKg, reps))
    }

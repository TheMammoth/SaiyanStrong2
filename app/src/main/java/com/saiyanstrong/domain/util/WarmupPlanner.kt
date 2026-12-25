package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.ChangedWarmup
import com.saiyanstrong.domain.model.EMPTY_BAR_KG
import com.saiyanstrong.domain.model.WarmupGoal
import com.saiyanstrong.domain.model.WarmupJumps
import com.saiyanstrong.domain.model.WarmupPlan
import com.saiyanstrong.domain.model.WarmupSet
import com.saiyanstrong.domain.model.WarmupSettings
import com.saiyanstrong.domain.model.WarmupStart
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Warm-up sets for a work set (docs/workout_spec.md, G4). */
object WarmupPlanner {
    const val MAX_SETS = 10
    const val MAX_START_REPS = 10
    val REST_OPTIONS = (30..300 step 15).toList()

    private const val FLOOR_START_KG = 60.0
    private const val START_SHARE = 0.4
    private const val HIGHEST_START_SHARE = 0.7
    private const val KG_PER_JUMP = 35.0
    private const val MOST_AUTOMATIC_SETS = 8
    private const val START_REPS = 5
    private const val REST_SEC = 120
    private const val MOST_CHANGED_REPS = 30

    fun plan(goal: WarmupGoal, settings: WarmupSettings): WarmupPlan {
        val roundKg = settings.roundKg ?: automaticRoundKg(goal)
        val startKg = settings.startKg ?: when (goal.start) {
            WarmupStart.EMPTY_BAR -> EMPTY_BAR_KG
            WarmupStart.FLOOR -> FLOOR_START_KG
            WarmupStart.SHARE -> (goal.weightKg * START_SHARE).roundedTo(roundKg).coerceAtLeast(roundKg)
        }
        val setCount = settings.setCount
            ?: (((goal.weightKg - startKg) / KG_PER_JUMP).roundToInt() + 1).coerceIn(1, MOST_AUTOMATIC_SETS)
        val jumps = settings.jumps ?: WarmupJumps.A_LITTLE_SMALLER
        val startReps = settings.startReps ?: START_REPS
        val weights = if (goal.weightKg <= startKg) emptyList() else weightsKg(goal, startKg, setCount, jumps, roundKg)
        val sets = weights.mapIndexedNotNull { place, kg ->
            val changed = settings.changed[place]
            when {
                changed != null -> WarmupSet(place, changedKg(changed.share * goal.weightKg, goal, roundKg), changed.reps, isChanged = true)
                kg != null -> WarmupSet(place, kg, repsAt(kg / goal.weightKg, startReps))
                else -> null
            }
        }
        return WarmupPlan(
            setCount, startKg, jumps, startReps, roundKg, settings.restSec ?: REST_SEC,
            startOptions = startOptions(goal, startKg, roundKg),
            roundOptions = if (goal.isDumbbell) listOf(1.0, 2.0, 2.5, 5.0) else listOf(1.0, 2.5, 5.0, 10.0),
            sets = sets.filter { goal.doneKg == null || it.weightKg > goal.doneKg }
        )
    }

    /** [set] gets [steps] × the rounding more kg and [reps] more reps. It stays between the last ticked warm-up and the work set. */
    fun change(settings: WarmupSettings, goal: WarmupGoal, plan: WarmupPlan, set: WarmupSet, steps: Int = 0, reps: Int = 0): WarmupSettings {
        val lowestKg = goal.doneKg?.let { it + plan.roundKg } ?: 0.0
        val kg = (set.weightKg + steps * plan.roundKg).coerceAtLeast(lowestKg).coerceAtMost(goal.weightKg)
        val changed = ChangedWarmup(kg / goal.weightKg, (set.reps + reps).coerceIn(1, MOST_CHANGED_REPS))
        return settings.copy(changed = settings.changed + (set.place to changed))
    }

    /** What is saved for the next workout: a set changed by hand only fits the same number of sets. */
    fun toRemember(settings: WarmupSettings, plan: WarmupPlan): WarmupSettings =
        if (settings.changed.isEmpty()) settings else settings.copy(setCount = plan.setCount)

    /** The work set decides, so all its warm-ups are in the same steps. */
    private fun automaticRoundKg(goal: WarmupGoal): Double = when {
        goal.isDumbbell -> goal.stepKg
        goal.weightKg >= 100 -> 5.0
        else -> 2.5
    }

    private val WarmupGoal.isDumbbell: Boolean get() = stepKg == 2.0

    /** One for each place; null = left out, because it isn't heavier than the one before or not lighter than the work set. */
    private fun weightsKg(goal: WarmupGoal, startKg: Double, setCount: Int, jumps: WarmupJumps, roundKg: Double): List<Double?> {
        // The last warm-up must not cost strength.
        val topKg = goal.weightKg * when {
            goal.reps <= 3 -> 0.92
            goal.reps <= 6 -> 0.88
            else -> 0.82
        }
        var heaviestKg = 0.0
        return List(setCount) { place ->
            val progress = if (setCount == 1) 0.0 else place / (setCount - 1.0)
            val kg = (startKg + (topKg - startKg) * (1 - (1 - progress).pow(jumps.curve))).roundedTo(roundKg)
            if (kg <= heaviestKg || kg >= goal.weightKg) null else kg.also { heaviestKg = it }
        }
    }

    private fun repsAt(share: Double, startReps: Int): Int = when {
        share < 0.5 -> startReps
        share < 0.65 -> minOf(3, startReps)
        share < 0.8 -> minOf(2, startReps)
        else -> 1
    }

    private fun changedKg(kg: Double, goal: WarmupGoal, roundKg: Double): Double = kg.roundedTo(roundKg).coerceIn(0.0, goal.weightKg)

    /** Up to 70% of the work set, and always the one in use and the empty bar. */
    private fun startOptions(goal: WarmupGoal, startKg: Double, roundKg: Double): List<Double> {
        val hasBar = goal.start != WarmupStart.SHARE
        val options = if (hasBar) generateSequence(40.0) { it + 10 } else generateSequence(roundKg) { it + roundKg }
        return (options.takeWhile { it <= goal.weightKg * HIGHEST_START_SHARE } + listOfNotNull(startKg, EMPTY_BAR_KG.takeIf { hasBar }))
            .distinct().sorted().toList()
    }

    private fun Double.roundedTo(stepKg: Double): Double = (this / stepKg).roundToLong() * stepKg
}

package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

const val EMPTY_BAR_KG = 20.0

/** Where the warm-up of a lift starts. */
@Serializable
enum class WarmupStart {
    EMPTY_BAR,
    /** The bar lies on the floor on plates of 45 cm: 60 kg. */
    FLOOR,
    /** Dumbbells, machines, cables and one-arm lifts have no empty bar: a share of the work set. */
    SHARE
}

/** How the jumps get smaller towards the work set; [curve] 1 = they don't. */
@Serializable
enum class WarmupJumps(val curve: Double, val label: String) {
    EVEN(1.0, "Even"), A_LITTLE_SMALLER(1.5, "A little smaller at the top"), SMALLER(2.0, "Smaller at the top")
}

/** What the user picked for the warm-up of one exercise; null = automatic. Saved as JSON, so a new field needs a default. */
@Serializable
data class WarmupSettings(
    val setCount: Int? = null,
    val startKg: Double? = null,
    val jumps: WarmupJumps? = null,
    val startReps: Int? = null,
    val roundKg: Double? = null,
    val restSec: Int? = null,
    /** [WarmupSet.place] → a set changed by hand. */
    val changed: Map<Int, ChangedWarmup> = emptyMap()
)

/** [share] of the work weight, so it fits another work weight too. */
@Serializable
data class ChangedWarmup(val share: Double, val reps: Int)

/** The work set to warm up for. */
data class WarmupGoal(
    val weightKg: Double,
    val reps: Int,
    val start: WarmupStart,
    /** [Exercise.weightStepKg] */
    val stepKg: Double,
    /** The last warm-up set already ticked: only heavier ones still follow. */
    val doneKg: Double? = null
)

/** [place] = its number in the calculation, from 0; it stays the same when a set is left out. */
data class WarmupSet(val place: Int, val weightKg: Double, val reps: Int, val isChanged: Boolean = false)

/** The [sets] and what they were calculated with. */
data class WarmupPlan(
    val setCount: Int,
    val startKg: Double,
    val jumps: WarmupJumps,
    val startReps: Int,
    val roundKg: Double,
    val restSec: Int,
    val startOptions: List<Double>,
    val roundOptions: List<Double>,
    /** Empty = the work set is too light, or no heavier set is left. */
    val sets: List<WarmupSet>
)

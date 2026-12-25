package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

/** How a planned set's weight is given. */
enum class TargetLoad {
    NONE, KG,
    /** % of the exercise's max. */
    PERCENT,
    RPE,
    /** % of the weight of the same exercise's top set. */
    TOP_SET_PERCENT
}

/** One planned set. [repsMin] = [repsMax] for fixed reps; with [isAmrap] it's "[repsMin] or more". Also part of [WorkoutDraft]. */
@Serializable
data class TemplateSet(
    val setType: SetType = SetType.WORK,
    val repsMin: Int,
    val repsMax: Int = repsMin,
    val isAmrap: Boolean = false,
    val loadMode: TargetLoad = TargetLoad.NONE,
    val targetKg: Double? = null,
    val targetPercent: Double? = null,
    val targetRpe: Float? = null,
    /** null = the exercise's or the default rest. */
    val restSec: Int? = null
)

/** An exercise of a template. No [sets] = no targets: it starts with one empty row. */
data class TemplateExercise(
    val exerciseId: Int,
    val name: String = "",
    val note: String? = null,
    val sets: List<TemplateSet> = emptyList(),
    /** As in [ExerciseLog]. */
    val supersetGroup: Int? = null,
    /** Kg added to the fixed kg targets after a workout with all reps done; null = off. */
    val progressionKg: Double? = null
)

/** A finished set as a target for next time. */
fun SetLog.toTemplateSet(): TemplateSet =
    TemplateSet(setType = setType, repsMin = reps, loadMode = TargetLoad.KG, targetKg = weightKg)

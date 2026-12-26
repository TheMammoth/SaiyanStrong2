package com.saiyanstrong.domain.model

import kotlinx.serialization.Serializable

/**
 * A running workout as it is kept on the phone until it's finished or thrown away. A new field needs a default, or an
 * update of the app can't read the file of the version before.
 */
@Serializable
data class WorkoutDraft(
    /** When it was opened. It never changes: the app knows the workout by it. What the user sees is [startMs]. */
    val startedMs: Long,
    /** Long breaks with the app closed; they don't count in the duration. */
    val pausedMs: Long = 0,
    /** The last change. */
    val savedMs: Long = 0,
    val templateId: Long? = null,
    val programDayId: Long? = null,
    val exercises: List<DraftExercise> = emptyList(),
    /** Exercise id → the style picked by hand. */
    val pickedStyles: Map<Int, Long?> = emptyMap(),
    val rest: DraftRest? = null,
    /** Typed by the user; empty = [planName], see [name]. */
    val title: String = "",
    val note: String = "",
    /** The name of the template, the program day or the workout it repeats. */
    val planName: String = "",
    /** The start the user picked; null = [startedMs]. */
    val pickedStartMs: Long? = null,
    /** When the last long break began; null = there was none, or a file of v0.132.0. */
    val lastBreakMs: Long? = null,
    /** Written just before the workout goes into the database: the date it gets there. */
    val finishDateMs: Long? = null
) {
    val startMs: Long get() = pickedStartMs ?: startedMs

    /** null = no set is ticked. */
    val firstSetMs: Long? get() = exercises.flatMap { it.sets }.minOfOrNull { it.timestampMs }

    /** What is saved with the finished workout; empty = it gets no name of its own. */
    val name: String get() = title.ifBlank { planName }

    val setCount: Int get() = exercises.sumOf { it.sets.size }

    /** The videos of its sets, also of sets that were unticked. */
    val analysisIds: List<Long>
        get() = exercises.flatMap { exercise -> exercise.sets.mapNotNull { it.analysisId } + exercise.currentRows.mapNotNull { it.analysisId } }

    /** Its videos that aren't analysed yet, also of sets that were unticked. */
    val clips: List<FilmedClip>
        get() = exercises.flatMap { exercise -> exercise.sets.mapNotNull { it.clip } + exercise.currentRows.mapNotNull { it.clip } }

    /** A video that [isThere] doesn't find is gone; its set stays. */
    fun withoutLostClips(isThere: (fileName: String) -> Boolean): WorkoutDraft {
        fun FilmedClip.found() = takeIf { isThere(it.fileName) }
        return copy(exercises = exercises.map { exercise ->
            exercise.copy(
                sets = exercise.sets.map { it.copy(clip = it.clip?.found()) }, rows = exercise.rows?.map { it.copy(clip = it.clip?.found()) }
            )
        })
    }

    /** The workout goes on at [nowMs]: more than [LONG_BREAK_MS] without a change counts as a break. */
    fun resumedAt(nowMs: Long): WorkoutDraft {
        val breakMs = nowMs - savedMs
        return if (savedMs > 0 && breakMs > LONG_BREAK_MS) copy(pausedMs = pausedMs + breakMs, lastBreakMs = savedMs) else this
    }

    companion object {
        const val LONG_BREAK_MS = 3L * 60 * 60 * 1000
    }
}

@Serializable
data class DraftExercise(
    val exerciseId: Int,
    val sets: List<SetLog> = emptyList(),
    val supersetGroup: Int? = null,
    /** Only in a file of v0.128.0: the number of rows not ticked yet, the planned ones included. */
    val openRows: Int = 0,
    /** All sets of the plan, also the ones already done; null = no plan. */
    val targets: List<TemplateSet>? = null,
    /** Only in a file of v0.128.0: the sets of the plan still to do; null = no plan. */
    val plannedRows: List<DraftPlannedRow>? = null,
    val templateNote: String? = null,
    /** Row → what the user typed or picked in it. */
    val typed: Map<String, RowInput> = emptyMap(),
    /** Rows not ticked yet, from the top; null = a file of v0.128.0. Read [currentRows]. */
    val rows: List<OpenRow>? = null,
    /** Its rows are the sets of an earlier workout; null = they aren't. */
    val repeatOf: RepeatOf? = null
) {
    val currentRows: List<OpenRow>
        get() {
            if (rows != null) return rows
            val planned = plannedRows.orEmpty().map {
                OpenRow("plan ${it.key}", it.target.setType, it.target, it.weightKg, maxKg = it.maxKg, restSec = it.target.restSec)
            }
            return (planned + List((openRows - planned.size).coerceAtLeast(0)) { OpenRow("row $it") })
                .map { row -> typed[row.key]?.setType?.let { row.copy(setType = it) } ?: row }
        }
}

/** A set that isn't ticked yet. What is typed in it is a [RowInput]. */
@Serializable
data class OpenRow(
    /** Never changes, and no other row or set of the exercise has it. */
    val key: String,
    val setType: SetType = SetType.WORK,
    /** The set of the template; null = an empty row. */
    val target: TemplateSet? = null,
    /** What the row starts with: the kg [target] comes to, or in an empty row the set ticked above it; null = last time's. */
    val weightKg: Double? = null,
    /** Only in an empty row, like [weightKg]. */
    val reps: Int? = null,
    /** The max [weightKg] was worked out from. */
    val maxKg: Double? = null,
    /** The rest after this set; null = the rest of the exercise. */
    val restSec: Int? = null,
    /** Of a set that was unticked: its style if it was picked by hand, and its video ([clip] = not analysed yet). */
    val style: PickedStyle? = null,
    val analysisId: Long? = null,
    val clip: FilmedClip? = null
) {
    /** The plan gives a weight, but what it's a share of isn't known: the kg cell starts empty. */
    val isWeightMissing: Boolean get() = target != null && weightKg == null && target.loadMode != TargetLoad.NONE
}

/** "Same as 18 Dec, 8 sets" */
@Serializable
data class RepeatOf(val dateMs: Long, val setCount: Int)

/** [id] null = "No style". */
@Serializable
data class PickedStyle(val id: Long?)

@Serializable
data class DraftPlannedRow(val key: Int, val target: TemplateSet, val weightKg: Double? = null, val maxKg: Double? = null)

/** What the user typed in a row that isn't ticked yet; null = as the row started. */
@Serializable
data class RowInput(
    val kg: String? = null,
    val reps: String? = null,
    val rpe: Float? = null,
    val isFailure: Boolean = false,
    /** Only in a file of v0.128.0, now in [OpenRow]. */
    val setType: SetType? = null
)

@Serializable
data class DraftRest(
    val exerciseId: Int, val endsMs: Long,
    /** The set it comes after ([SetLog.timestampMs]). */
    val setMs: Long? = null,
    /** All of the rest; null = a file of v0.130.0 or older. */
    val totalSec: Int? = null,
    /** What the notification says comes next. */
    val next: String? = null
)

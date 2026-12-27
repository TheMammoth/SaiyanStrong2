package com.zudon.app.presentation.screens.workout

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.MuscleGroup
import com.zudon.app.domain.model.OpenRow
import com.zudon.app.domain.model.RepeatOf
import com.zudon.app.domain.model.RunningRest
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.model.TargetLoad
import com.zudon.app.domain.model.TemplateSet
import com.zudon.app.domain.model.WarmupStart
import com.zudon.app.domain.usecase.ExerciseMax
import com.zudon.app.domain.usecase.LiftMax
import com.zudon.app.presentation.theme.ZudonTheme

private fun exercise(id: Int, name: String, category: ExerciseCategory, muscle: MuscleGroup) =
    Exercise(id, name, category, listOf(muscle), emptyList(), "", "")

private val deadlift = exercise(1, "Romanian Deadlift (Barbell)", ExerciseCategory.HINGE, MuscleGroup.ERECTOR_SPINAE)
private val others = listOf(
    exercise(2, "Barbell row", ExerciseCategory.PULL, MuscleGroup.ERECTOR_SPINAE),
    exercise(3, "Bench press", ExerciseCategory.PUSH, MuscleGroup.PECTORALIS_MAJOR),
    exercise(4, "Front squat", ExerciseCategory.SQUAT, MuscleGroup.ERECTOR_SPINAE)
)
private const val START_MS = 1_766_600_000_000
private val target = TemplateSet(repsMin = 5, loadMode = TargetLoad.RPE, targetRpe = 8f)

internal val barPreviewState = ActiveWorkoutUiState(
    isLoaded = true,
    exerciseLogs = listOf(
        ExerciseLog(
            1, deadlift,
            listOf(
                SetLog(setNumber = 1, weightKg = 140.0, reps = 5, setType = SetType.WARMUP, timestampMs = START_MS),
                SetLog(setNumber = 2, weightKg = 202.5, reps = 5, rpe = 7f, timestampMs = START_MS + 1)
            ), 0
        )
    ) + others.mapIndexed { index, exercise ->
        ExerciseLog(exercise = exercise, sets = emptyList(), orderIndex = index + 1, supersetGroup = if (index < 2) 1 else null)
    },
    previousPerformance = mapOf(1 to List(3) { SetLog(setNumber = it + 1, weightKg = 200.0, reps = 5, rpe = 7f, timestampMs = START_MS - it) }) +
        (2 to List(3) { SetLog(setNumber = it + 1, weightKg = 90.0, reps = 8, timestampMs = START_MS - it) }),
    repeats = mapOf(3 to RepeatOf(START_MS, 8)),
    openRows = (2..4).associateWith { listOf(OpenRow("row 0")) } +
        (1 to listOf(OpenRow("row 2", target = target, weightKg = 202.5, maxKg = 235.0), OpenRow("row 3", restSec = 300), OpenRow("row 4"))),
    targets = mapOf(1 to listOf(target, target, target)),
    exerciseNotes = mapOf(1 to "Belt on the 3rd hole"),
    warmupStarts = (1..4).associateWith { WarmupStart.EMPTY_BAR },
    currentExerciseId = 1, openExerciseIds = setOf(1)
)

@Composable
private fun WorkoutPreviewOf(uiState: ActiveWorkoutUiState) = ZudonTheme {
    ActiveWorkoutContent(uiState, RowInputs(), NoActions, WorkoutStart(START_MS, note = "Slept badly"), elapsedSeconds = { 1_471 }, restSeconds = { 84 },
        maxes = (1..3).associateWith { LiftMax(ExerciseMax(autoKg = 230.0, fixedKg = null)) })
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f, widthDp = 320)
@Composable
private fun ActiveWorkoutPreview() = WorkoutPreviewOf(barPreviewState.copy(rest = RunningRest(1, START_MS, START_MS + 1, totalSec = 240)))

@Preview(name = "Superset open, a set deleted", heightDp = 1800)
@Composable
private fun ActiveWorkoutSupersetPreview() = WorkoutPreviewOf(
    barPreviewState.copy(currentExerciseId = 2, openExerciseIds = setOf(2, 3), undo = DeletedSet(1, 2, SetLog(setNumber = 3, weightKg = 200.0, reps = 5)))
)

@PreviewLightDark
@Composable
private fun ActiveWorkoutEmptyPreview() = WorkoutPreviewOf(ActiveWorkoutUiState(isLoaded = true))

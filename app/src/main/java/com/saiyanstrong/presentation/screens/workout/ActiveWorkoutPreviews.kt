package com.saiyanstrong.presentation.screens.workout

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.MuscleGroup
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.TargetLoad
import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.presentation.theme.SaiyanTheme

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

private val previewState = ActiveWorkoutUiState(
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
    previousPerformance = mapOf(1 to List(3) { SetLog(setNumber = it + 1, weightKg = 200.0, reps = 5, rpe = 7f, timestampMs = START_MS - it) }),
    pendingSetCounts = mapOf(1 to 2, 2 to 1, 3 to 1, 4 to 1),
    plannedSets = mapOf(1 to listOf(PlannedSet(2, target, 202.5, 235.0))),
    targets = mapOf(1 to listOf(target, target, target)),
    exerciseNotes = mapOf(1 to "Belt on the 3rd hole"),
    restTimerForExerciseId = 1, restTimerSecondsRemaining = 84, currentExerciseId = 1, openExerciseIds = setOf(1)
)

@Composable
private fun WorkoutPreviewOf(uiState: ActiveWorkoutUiState) = SaiyanTheme {
    ActiveWorkoutContent(uiState, RowInputs(), NoActions, startedMs = START_MS, elapsedSeconds = { 1_471 })
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f, widthDp = 320)
@Composable
private fun ActiveWorkoutPreview() = WorkoutPreviewOf(previewState)

@Preview(name = "Superset open, a set deleted", heightDp = 1800)
@Composable
private fun ActiveWorkoutSupersetPreview() = WorkoutPreviewOf(
    previewState.copy(currentExerciseId = 2, openExerciseIds = setOf(2, 3), deletedSet = DeletedSet(1, 2, SetLog(setNumber = 3, weightKg = 200.0, reps = 5)))
)

@PreviewLightDark
@Composable
private fun ActiveWorkoutEmptyPreview() = WorkoutPreviewOf(ActiveWorkoutUiState(isLoaded = true))

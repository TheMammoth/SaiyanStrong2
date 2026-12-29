package com.zudon.app.presentation.navigation

import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.zudon.app.domain.model.PendingClip
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.util.SetPlace
import com.zudon.app.presentation.components.CleanBoxes
import com.zudon.app.presentation.screens.barpath.BarPathCaptureScreen
import com.zudon.app.presentation.screens.workout.ActiveWorkoutViewModel
import com.zudon.app.presentation.screens.workout.RowId
import com.zudon.app.presentation.theme.AlwaysNight

/** Opens the camera for a set of the running workout. [rowKey] = the row it is in, if it isn't ticked yet.
 * [clipFile] = no camera, its video that isn't analysed yet. */
internal fun NavHostController.filmSet(exerciseId: Int, place: SetPlace, set: SetLog, rowKey: String? = null, clipFile: String? = null) {
    if (currentDestination?.route != Screen.ActiveWorkout.route) return // the second tap of a double tap
    navigate(
        Screen.BarPathCapture.createWorkoutRoute(exerciseId, place, set.weightKg, set.reps, set.rpe, set.setType.name, set.styleId, rowKey, clipFile)
    )
}

/** A video of a finished workout that isn't analysed yet. A double tap opens it once. */
internal fun NavHostController.openClip(clip: PendingClip, fromHome: Boolean = false) =
    navigate(Screen.BarPathCapture.createClipRoute(clip, fromHome)) { launchSingleTop = true }

internal fun NavGraphBuilder.barPathCapture(navController: NavHostController) = composable(
    route = Screen.BarPathCapture.route,
    arguments = listOf(
        navArgument("exerciseId") { type = NavType.IntType; defaultValue = -1 },
        navArgument("setLogId") { type = NavType.LongType; defaultValue = -1L },
        navArgument("weightKg") { type = NavType.FloatType; defaultValue = -1f },
        navArgument("reps") { type = NavType.IntType; defaultValue = -1 },
        navArgument("rpe") { type = NavType.FloatType; defaultValue = -1f },
        navArgument("setIndex") { type = NavType.IntType; defaultValue = -1 },
        navArgument("setPlace") { type = NavType.StringType; defaultValue = "" },
        navArgument("setType") { type = NavType.StringType; defaultValue = "WORK" },
        navArgument("analysisId") { type = NavType.LongType; defaultValue = -1L },
        navArgument("duo") { type = NavType.BoolType; defaultValue = false },
        navArgument("styleId") { type = NavType.LongType; defaultValue = -1L },
        navArgument("rowKey") { type = NavType.StringType; defaultValue = "" },
        navArgument("clipFile") { type = NavType.StringType; defaultValue = "" },
        navArgument("fromHome") { type = NavType.BoolType; defaultValue = false }
    )
) { entry ->
    // The running workout under this screen; null = opened from somewhere else. By id: its route has arguments.
    val workoutEntry = remember(entry) {
        val workoutId = navController.graph.first { it.route == Screen.ActiveWorkout.route }.id
        runCatching { navController.getBackStackEntry(workoutId) }.getOrNull()
    }
    val rowKey = entry.arguments?.getString("rowKey").orEmpty()
    // STOP logs the set in the running workout itself. If Android closed the app meanwhile, this reads it from its file again.
    val setIndex = entry.arguments?.getInt("setIndex") ?: -1
    val workout: ActiveWorkoutViewModel? = if (setIndex < 0 || workoutEntry == null) null else hiltViewModel(workoutEntry)
    val row = RowId(entry.arguments?.getInt("exerciseId") ?: -1, rowKey)
    val clipSet = remember(workout) { workout?.videoLinks?.clipSet(row.exerciseId, setIndex) }
    AlwaysNight { CleanBoxes {
        BarPathCaptureScreen(
            onDone = { navController.popBackStack() },
            onOpenDuo = { analysisB, repA, repB -> navController.navigate(Screen.DuoCompare.createRoute(analysisB, repA, repB)) },
            onFilmed = { stoppedMs -> if (rowKey.isNotEmpty()) workout?.onFilmed(row, stoppedMs) },
            clipSet = clipSet,
            onNextClip = { clip ->
                navController.navigate(Screen.BarPathCapture.createClipRoute(clip, fromHome = true)) {
                    popUpTo(Screen.BarPathCapture.route) { inclusive = true }
                }
            },
            // The workout reads these from its own saved state.
            onWorkoutLink = { link ->
                workoutEntry?.savedStateHandle?.set(
                    BAR_PATH_LINK_KEY, "${link.exerciseId}:${link.setIndex}:${link.analysisId}:${link.setType.name}:${link.clipFile.orEmpty()}"
                )
            },
            onWorkoutRepsUpdate = { update ->
                workoutEntry?.savedStateHandle?.set(BAR_PATH_REPS_KEY, "${update.exerciseId}:${update.setIndex}:${update.reps}")
            }
        )
    } }
}

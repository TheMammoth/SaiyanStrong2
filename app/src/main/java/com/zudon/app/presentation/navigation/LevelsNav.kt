package com.zudon.app.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.zudon.app.domain.util.StageStep
import com.zudon.app.domain.util.stageNamed
import com.zudon.app.presentation.screens.stage.LevelsScreen
import com.zudon.app.presentation.screens.stage.NewStageScreen

/** The page with all levels, the page of a new level, and that page once more to look at. */
internal fun NavGraphBuilder.levelPages(navController: NavHostController) {
    composable(Screen.Levels.route) {
        LevelsScreen(
            onBack = { navController.popBackStack() },
            onReplay = { step ->
                // Not twice with a double tap.
                if (navController.isOn(Screen.Levels)) navController.navigate(Screen.LevelReplay.createRoute(step))
            }
        )
    }

    // At once: the hit starts with the page.
    composable(Screen.NewStage.route, enterTransition = { EnterTransition.None }) { entry ->
        val step = entry.stageStep()
        // Null only when Android brings back this page of a version that had other levels.
        if (step == null) LaunchedEffect(Unit) { navController.popBackStack() }
        else NewStageScreen(step, onContinue = { navController.popBackStack() }, onAllLevels = { navController.navigate(Screen.Levels.route) })
    }

    composable(Screen.LevelReplay.route, enterTransition = { EnterTransition.None }) { entry ->
        val step = entry.stageStep()
        if (step == null) LaunchedEffect(Unit) { navController.popBackStack() }
        // A double tap on "Back" must not close the list too.
        else NewStageScreen(step, onContinue = { if (navController.isOn(Screen.LevelReplay)) navController.popBackStack() }, onAllLevels = null)
    }
}

private fun NavHostController.isOn(screen: Screen) = currentDestination?.route == screen.route

private fun NavBackStackEntry.stageStep(): StageStep? {
    val from = stageNamed(arguments?.getString("from")) ?: return null
    val to = stageNamed(arguments?.getString("to")) ?: return null
    return StageStep(from, to)
}

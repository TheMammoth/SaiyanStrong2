package com.saiyanstrong.presentation.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import com.saiyanstrong.presentation.theme.SystemBars
import com.saiyanstrong.presentation.theme.MangaNight
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.AlwaysNight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.saiyanstrong.presentation.screens.barpath.BarPathCaptureScreen
import com.saiyanstrong.presentation.screens.barpath.DuoCompareScreen
import com.saiyanstrong.presentation.screens.recaps.RecapScreen
import com.saiyanstrong.PendingRecapNavigation
import com.saiyanstrong.PendingWorkoutNavigation
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import com.saiyanstrong.presentation.screens.recaps.RecapsScreen
import com.saiyanstrong.presentation.screens.biomechanics.ArchetypeSelectionScreen
import com.saiyanstrong.presentation.screens.biomechanics.BiomechanicsCompareScreen
import com.saiyanstrong.presentation.screens.biomechanics.BiomechanicsVisualizerScreen
import com.saiyanstrong.presentation.screens.biomechanics.CustomProportionsScreen
import com.saiyanstrong.presentation.screens.biomechanics.LiftSelectorScreen
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.util.StageStep
import com.saiyanstrong.presentation.screens.coach.AthleteDetailScreen
import com.saiyanstrong.presentation.screens.coach.CoachDashboardScreen
import com.saiyanstrong.presentation.screens.coach.CoachSettingsScreen
import com.saiyanstrong.presentation.screens.exercises.ExerciseBrowserScreen
import com.saiyanstrong.presentation.screens.exercises.ExerciseDetailScreen
import com.saiyanstrong.presentation.screens.history.HistoryScreen
import com.saiyanstrong.presentation.screens.home.HomeScreen
import com.saiyanstrong.presentation.screens.onboarding.OnboardingScreen
import com.saiyanstrong.presentation.screens.session_complete.SessionCompleteScreen
import com.saiyanstrong.presentation.screens.settings.SettingsScreen
import com.saiyanstrong.presentation.screens.stage.NewStageScreen
import com.saiyanstrong.presentation.screens.workout.ActiveWorkoutScreen
import com.saiyanstrong.presentation.screens.program.BuiltInProgramScreen
import com.saiyanstrong.presentation.screens.program.ProgramEditorScreen
import com.saiyanstrong.presentation.screens.program.ProgramsScreen
import com.saiyanstrong.presentation.screens.program.TodayProgramCard
import com.saiyanstrong.presentation.screens.template.TemplateEditorScreen
import com.saiyanstrong.presentation.screens.workout.RunningWorkoutCard
import com.saiyanstrong.presentation.screens.workout.WorkoutLandingScreen
import com.saiyanstrong.presentation.screens.workout.rememberWorkoutStarter

@Composable
fun NavGraph() {
    val navController = rememberNavController()
    // A recap opened from its "ready" notification.
    val pendingRecap = PendingRecapNavigation.pending
    LaunchedEffect(pendingRecap) {
        val (kind, start) = pendingRecap ?: return@LaunchedEffect
        PendingRecapNavigation.pending = null
        runCatching { navController.navigate(Screen.Recap.createRoute(kind.name, start)) }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Screen.Home.route

    val workout = rememberWorkoutStarter(navController)
    val openWorkout = PendingWorkoutNavigation.isPending
    LaunchedEffect(openWorkout) {
        if (!openWorkout) return@LaunchedEffect
        // The app starts on this screen and goes on by itself.
        val route = navController.currentBackStackEntryFlow.first { it.destination.route != Screen.Onboarding.route }.destination.route.orEmpty()
        PendingWorkoutNavigation.isPending = false
        // While filming or looking at a video the app only comes to the front.
        if (!route.startsWith("bar_path_capture") && route != Screen.DuoCompare.route) workout.openRunning()
    }
    val runningCard: (@Composable () -> Unit)? = workout.running?.let { draft ->
        { RunningWorkoutCard(draft, workout.onContinue, workout.onThrowAway) }
    }

    val showBottomBar = currentRoute != Screen.ActiveWorkout.route && currentRoute != Screen.TemplateEditor.route &&
            currentRoute != Screen.ProgramEditor.route && currentRoute != Screen.BuiltInProgram.route &&
            currentRoute != Screen.Onboarding.route &&
            !currentRoute.startsWith("session_complete") && currentRoute != Screen.NewStage.route &&
            !currentRoute.startsWith("bar_path_capture") &&
            !currentRoute.startsWith("biomechanics_lift") &&
            !currentRoute.startsWith("biomechanics_visualizer") &&
            !currentRoute.startsWith("biomechanics_compare") &&
            !currentRoute.startsWith("biomechanics_custom") &&
            !currentRoute.startsWith("recap")

    // The video screens are always dark, whatever the setting.
    val isNight = LocalManga.current.isNight || currentRoute.startsWith("bar_path_capture") || currentRoute == Screen.DuoCompare.route
    SystemBars(night = isNight, darkNavigationBar = isNight || showBottomBar)

    Scaffold(
        containerColor = if (isNight) MangaNight.paper else LocalManga.current.paper,
        bottomBar = {
            if (showBottomBar) {
                SaiyanBottomBar(currentRoute = currentRoute) { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Onboarding.route,
            // Consumed, or a screen with its own Scaffold would add the same space again.
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(
                route = Screen.Onboarding.route,
                arguments = listOf(navArgument("replay") { type = NavType.BoolType; defaultValue = false })
            ) { backStackEntry ->
                val replay = backStackEntry.arguments?.getBoolean("replay") ?: false
                OnboardingScreen(
                    onFinished = {
                        if (replay) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(Screen.Home.route) {
                                popUpTo(Screen.Onboarding.route) { inclusive = true }
                            }
                        }
                    }
                )
            }

            composable(Screen.Home.route) {
                HomeScreen(
                    onStartWorkout = { navController.navigate(Screen.WorkoutLanding.route) },
                    onViewHistory = { navController.navigate(Screen.History.route) },
                    onSettings = { navController.navigate(Screen.Settings.route) },
                    onStartBarPathAnalysis = { exerciseId ->
                        navController.navigate(Screen.BarPathCapture.createStandaloneRoute(exerciseId))
                    },
                    onOpenCoachUpgrade = { navController.navigate(Screen.CoachSettings.route) },
                    onOpenRecaps = { navController.navigate(Screen.Recaps.route) },
                    onOpenWeek = { navController.navigate(Screen.Week.route) },
                    onOpenBuiltIn = { key -> navController.navigate(Screen.BuiltInProgram.createRoute(key)) },
                    onOpenPrograms = { navController.navigate(Screen.Programs.route) },
                    programCard = { TodayProgramCard(onStart = workout::startDay, isMainAction = runningCard == null) },
                    runningCard = runningCard
                )
            }

            composable(Screen.Week.route) {
                com.saiyanstrong.presentation.screens.week.WeekScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.Recaps.route) {
                RecapsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenRecap = { kind, start -> navController.navigate(Screen.Recap.createRoute(kind.name, start)) }
                )
            }

            composable(
                route = Screen.Recap.route,
                arguments = listOf(
                    navArgument("kind") { type = NavType.StringType },
                    navArgument("startMs") { type = NavType.LongType }
                )
            ) {
                RecapScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.WorkoutLanding.route) {
                WorkoutLandingScreen(
                    onStartEmpty = { workout.start(Screen.ActiveWorkout.createRoute()) },
                    onStartTemplate = { templateId -> workout.start(Screen.ActiveWorkout.createRoute(templateId = templateId)) },
                    onRepeat = { sessionId -> workout.start(Screen.ActiveWorkout.createRoute(repeatSessionId = sessionId)) },
                    onEditTemplate = { templateId -> navController.navigate(Screen.TemplateEditor.createRoute(templateId)) },
                    onOpenPrograms = { navController.navigate(Screen.Programs.route) },
                    programCard = { TodayProgramCard(onStart = workout::startDay, isMainAction = runningCard == null) },
                    runningCard = runningCard
                )
            }

            composable(Screen.Programs.route) {
                ProgramsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenProgram = { programId -> navController.navigate(Screen.ProgramEditor.createRoute(programId)) },
                    onOpenBuiltIn = { key -> navController.navigate(Screen.BuiltInProgram.createRoute(key)) },
                    programCard = { TodayProgramCard(onStart = workout::startDay) }
                )
            }

            composable(Screen.BuiltInProgram.route) {
                BuiltInProgramScreen(
                    onBack = { navController.popBackStack() },
                    onCreated = { programId ->
                        navController.navigate(Screen.ProgramEditor.createRoute(programId)) { popUpTo(Screen.Programs.route) }
                    }
                )
            }

            composable(
                route = Screen.ProgramEditor.route,
                arguments = listOf(navArgument("programId") { type = NavType.LongType })
            ) {
                ProgramEditorScreen(
                    onBack = { navController.popBackStack() },
                    onEditDay = { templateId -> navController.navigate(Screen.TemplateEditor.createRoute(templateId, programDay = true)) }
                )
            }

            composable(
                route = Screen.TemplateEditor.route,
                arguments = listOf(
                    navArgument("templateId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("programDay") { type = NavType.BoolType; defaultValue = false }
                )
            ) {
                TemplateEditorScreen(onClose = { navController.popBackStack() })
            }

            composable(
                route = Screen.ActiveWorkout.route,
                arguments = listOf(
                    navArgument("templateId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("repeatSessionId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("programDayId") { type = NavType.LongType; defaultValue = -1L }
                )
            ) { entry ->
                // Results the bar-path screen writes onto this entry (see the capture route below).
                val barPathLink by entry.savedStateHandle.getStateFlow<String?>(BAR_PATH_LINK_KEY, null).collectAsState()
                val barPathReps by entry.savedStateHandle.getStateFlow<String?>(BAR_PATH_REPS_KEY, null).collectAsState()
                ActiveWorkoutScreen(
                    barPathLink = barPathLink,
                    barPathReps = barPathReps,
                    onBarPathLinkConsumed = { entry.savedStateHandle[BAR_PATH_LINK_KEY] = null },
                    onBarPathRepsConsumed = { entry.savedStateHandle[BAR_PATH_REPS_KEY] = null },
                    onWorkoutFinished = { sessionId ->
                        navController.navigate(Screen.SessionComplete.createRoute(sessionId, isJustFinished = true)) {
                            popUpTo(Screen.Home.route)
                        }
                    },
                    onMinimise = { navController.navigate(Screen.History.route) },
                    onRecordBarPath = { exerciseId, setIndex, set ->
                        navController.navigate(
                            Screen.BarPathCapture.createWorkoutRoute(exerciseId, setIndex, set.weightKg, set.reps, set.rpe, set.setType.name, set.styleId)
                        )
                    },
                    onOpenAnalysis = { analysisId -> navController.navigate(Screen.BarPathCapture.createOpenRoute(analysisId)) }
                )
            }

            composable(
                route = Screen.BarPathCapture.route,
                arguments = listOf(
                    navArgument("exerciseId") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("setLogId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("weightKg") { type = NavType.FloatType; defaultValue = -1f },
                    navArgument("reps") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("rpe") { type = NavType.FloatType; defaultValue = -1f },
                    navArgument("setIndex") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("setType") { type = NavType.StringType; defaultValue = "WORK" },
                    navArgument("analysisId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("duo") { type = NavType.BoolType; defaultValue = false },
                    navArgument("styleId") { type = NavType.LongType; defaultValue = -1L }
                )
            ) {
                // The active workout (when it opened this) reads these from its own saved state.
                val workoutState = navController.previousBackStackEntry?.savedStateHandle
                AlwaysNight {
                    BarPathCaptureScreen(
                        onDone = { navController.popBackStack() },
                        onOpenDuo = { analysisB, repA, repB ->
                            navController.navigate(Screen.DuoCompare.createRoute(analysisB, repA, repB))
                        },
                        onWorkoutLink = { link ->
                            workoutState?.set(
                                BAR_PATH_LINK_KEY, "${link.exerciseId}:${link.setIndex}:${link.analysisId}:${link.setType.name}"
                            )
                        },
                        onWorkoutRepsUpdate = { update ->
                            workoutState?.set(BAR_PATH_REPS_KEY, "${update.exerciseId}:${update.setIndex}:${update.reps}")
                        }
                    )
                }
            }

            composable(
                route = Screen.SessionComplete.route,
                arguments = listOf(
                    navArgument("sessionId") { type = NavType.LongType },
                    navArgument("finished") { type = NavType.BoolType; defaultValue = false }
                )
            ) {
                SessionCompleteScreen(
                    onRepeat = { sessionId -> workout.start(Screen.ActiveWorkout.createRoute(repeatSessionId = sessionId)) },
                    onDone = { newStage ->
                        navController.navigate(newStage?.let(Screen.NewStage::createRoute) ?: Screen.Home.route) {
                            popUpTo(Screen.Home.route) { inclusive = newStage == null }
                        }
                    },
                    onDeleted = { navController.popBackStack() },
                    onOpenAnalysis = { analysisId -> navController.navigate(Screen.BarPathCapture.createOpenRoute(analysisId)) },
                    onCompareAnalysis = { analysisId ->
                        navController.navigate(Screen.BarPathCapture.createOpenRoute(analysisId, openDuo = true))
                    },
                    onOpenBodyMeasurements = { navController.navigate(Screen.BodyMeasurements.route) }
                )
            }

            composable(Screen.NewStage.route) { entry ->
                fun stage(name: String) = SaiyanStage.valueOf(checkNotNull(entry.arguments?.getString(name)))
                NewStageScreen(StageStep(stage("from"), stage("to")), onContinue = { navController.popBackStack() })
            }

            composable(
                route = Screen.DuoCompare.route,
                arguments = listOf(
                    navArgument("analysisB") { type = NavType.LongType },
                    navArgument("repA") { type = NavType.IntType },
                    navArgument("repB") { type = NavType.IntType }
                )
            ) {
                AlwaysNight { DuoCompareScreen(onBack = { navController.popBackStack() }) }
            }

            composable(Screen.History.route) {
                HistoryScreen(
                    onSessionClick = { sessionId ->
                        navController.navigate(Screen.SessionComplete.createRoute(sessionId))
                    },
                    onOpenRecaps = { navController.navigate(Screen.Recaps.route) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Exercises.route) {
                ExerciseBrowserScreen(
                    onExerciseClick = { exerciseId ->
                        navController.navigate(Screen.ExerciseDetail.createRoute(exerciseId))
                    },
                    onOpenBody = { navController.navigate(Screen.BiomechanicsSelection.route) }
                )
            }

            composable(
                route = Screen.ExerciseDetail.route,
                arguments = listOf(navArgument("exerciseId") { type = NavType.IntType })
            ) {
                ExerciseDetailScreen(
                    onBack = { navController.popBackStack() },
                    onFilmSet = { exerciseId, styleId ->
                        navController.navigate(Screen.BarPathCapture.createStandaloneRoute(exerciseId, styleId))
                    },
                    onOpenBodyMeasurements = { navController.navigate(Screen.BodyMeasurements.route) },
                    onOpenCoachUpgrade = { navController.navigate(Screen.CoachSettings.route) },
                    onOpenExercise = { navController.navigate(Screen.ExerciseDetail.createRoute(it)) }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onReplayIntro = { navController.navigate(Screen.Onboarding.createRoute(replay = true)) },
                    onManageCoachMode = { navController.navigate(Screen.CoachSettings.route) },
                    onOpenBodyMeasurements = { navController.navigate(Screen.BodyMeasurements.route) },
                    onOpenRomList = { navController.navigate(Screen.RomList.route) }
                )
            }

            composable(Screen.BodyMeasurements.route) {
                com.saiyanstrong.presentation.screens.body.BodyMeasurementsScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.RomList.route) {
                com.saiyanstrong.presentation.screens.exercises.RomListScreen(
                    onBack = { navController.popBackStack() },
                    onExerciseClick = { navController.navigate(Screen.ExerciseDetail.createRoute(it)) }
                )
            }

            composable(Screen.CoachSettings.route) {
                CoachSettingsScreen(
                    onBack = { navController.popBackStack() },
                    onViewDashboard = { navController.navigate(Screen.CoachDashboard.route) }
                )
            }

            composable(Screen.CoachDashboard.route) {
                CoachDashboardScreen(
                    onBack = { navController.popBackStack() },
                    onAthleteClick = { athleteId -> navController.navigate(Screen.AthleteDetail.createRoute(athleteId)) }
                )
            }

            composable(
                route = Screen.AthleteDetail.route,
                arguments = listOf(navArgument("athleteId") { type = NavType.StringType })
            ) {
                AthleteDetailScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.BiomechanicsSelection.route) {
                ArchetypeSelectionScreen(
                    onOpenBodyMeasurements = { navController.navigate(Screen.BodyMeasurements.route) },
                    onBack = { navController.popBackStack() },
                    onArchetypeChosen = { archetype ->
                        if (archetype == Archetype.CUSTOM) {
                            navController.navigate(Screen.CustomProportions.route)
                        } else {
                            navController.navigate(Screen.BiomechanicsLiftSelector.createRoute(archetype.name))
                        }
                    },
                    onCompareAll = {
                        val fixedArchetypes = Archetype.FIXED.map { it.name }
                        navController.navigate(
                            Screen.BiomechanicsCompare.createRoute(fixedArchetypes, LiftType.SQUAT.name)
                        )
                    }
                )
            }

            composable(Screen.CustomProportions.route) {
                CustomProportionsScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = {
                        navController.navigate(
                            Screen.BiomechanicsVisualizer.createRoute(Archetype.CUSTOM.name, LiftType.SQUAT.name)
                        ) {
                            popUpTo(Screen.BiomechanicsSelection.route)
                        }
                    }
                )
            }

            composable(
                route = Screen.BiomechanicsLiftSelector.route,
                arguments = listOf(navArgument("archetype") { type = NavType.StringType })
            ) { backStackEntry ->
                val archetype = Archetype.valueOf(backStackEntry.arguments?.getString("archetype") ?: Archetype.PROPORTIONAL.name)
                LiftSelectorScreen(
                    archetype = archetype,
                    onLiftChosen = { lift ->
                        navController.navigate(Screen.BiomechanicsVisualizer.createRoute(archetype.name, lift.name))
                    }
                )
            }

            composable(
                route = Screen.BiomechanicsVisualizer.route,
                arguments = listOf(
                    navArgument("archetype") { type = NavType.StringType },
                    navArgument("lift") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val archetype = backStackEntry.arguments?.getString("archetype") ?: Archetype.PROPORTIONAL.name
                val lift = backStackEntry.arguments?.getString("lift") ?: LiftType.SQUAT.name
                BiomechanicsVisualizerScreen(
                    onBack = { navController.popBackStack() },
                    onCompare = {
                        navController.navigate(
                            Screen.BiomechanicsCompare.createRoute(
                                listOf(archetype, Archetype.entries.first { it.name != archetype }.name),
                                lift
                            )
                        )
                    }
                )
            }

            composable(
                route = Screen.BiomechanicsCompare.route,
                arguments = listOf(
                    navArgument("archetypes") { type = NavType.StringType },
                    navArgument("lift") { type = NavType.StringType }
                )
            ) {
                BiomechanicsCompareScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

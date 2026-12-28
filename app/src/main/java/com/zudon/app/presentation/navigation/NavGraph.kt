package com.zudon.app.presentation.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import com.zudon.app.presentation.theme.SystemBars
import com.zudon.app.presentation.theme.MangaNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.AlwaysNight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.zudon.app.presentation.screens.barpath.DuoCompareScreen
import com.zudon.app.presentation.screens.recaps.RecapScreen
import com.zudon.app.PendingRecapNavigation
import com.zudon.app.PendingWorkoutNavigation
import kotlinx.coroutines.flow.first
import androidx.compose.animation.EnterTransition
import androidx.compose.runtime.LaunchedEffect
import com.zudon.app.presentation.screens.recaps.RecapsScreen
import com.zudon.app.presentation.screens.biomechanics.ArchetypeSelectionScreen
import com.zudon.app.presentation.screens.biomechanics.BiomechanicsCompareScreen
import com.zudon.app.presentation.screens.biomechanics.BiomechanicsVisualizerScreen
import com.zudon.app.presentation.screens.biomechanics.CustomProportionsScreen
import com.zudon.app.presentation.screens.biomechanics.LiftSelectorScreen
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.util.StageStep
import com.zudon.app.domain.util.stageNamed
import com.zudon.app.presentation.screens.coach.AthleteDetailScreen
import com.zudon.app.presentation.screens.coach.CoachDashboardScreen
import com.zudon.app.presentation.screens.coach.CoachSettingsScreen
import com.zudon.app.presentation.screens.exercises.ExerciseBrowserScreen
import com.zudon.app.presentation.screens.exercises.ExerciseDetailScreen
import com.zudon.app.presentation.screens.history.HistoryScreen
import com.zudon.app.presentation.screens.home.HomeScreen
import com.zudon.app.presentation.screens.home.PendingClipsLine
import com.zudon.app.presentation.screens.onboarding.OnboardingScreen
import com.zudon.app.presentation.screens.recaps.opening.OpeningExampleScreen
import com.zudon.app.presentation.screens.session_complete.SessionCompleteScreen
import com.zudon.app.presentation.screens.settings.RestoreOffer
import com.zudon.app.presentation.screens.settings.SettingsScreen
import com.zudon.app.presentation.screens.stage.LevelsScreen
import com.zudon.app.presentation.screens.stage.NewStageScreen
import com.zudon.app.presentation.screens.workout.ActiveWorkoutScreen
import com.zudon.app.presentation.screens.program.BuiltInProgramScreen
import com.zudon.app.presentation.screens.program.ProgramEditorScreen
import com.zudon.app.presentation.screens.program.ProgramsScreen
import com.zudon.app.presentation.screens.program.TodayProgramCard
import com.zudon.app.presentation.screens.template.TemplateEditorScreen
import com.zudon.app.presentation.screens.workout.GoFlash
import com.zudon.app.presentation.screens.workout.RunningWorkoutBar
import com.zudon.app.presentation.screens.workout.WorkoutLandingScreen
import com.zudon.app.presentation.screens.workout.hasWorkoutScreen
import com.zudon.app.presentation.screens.workout.minimiseWorkout
import com.zudon.app.presentation.screens.workout.rememberWorkoutStarter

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
    val isWorkoutRunning = workout.running != null

    // Measuring the body, step by step: the bar would cover the buttons.
    var isMeasuringBody by rememberSaveable { mutableStateOf(false) }
    val showBottomBar = !(currentRoute == Screen.BodyMeasurements.route && isMeasuringBody) &&
            currentRoute != Screen.ActiveWorkout.route && currentRoute != Screen.TemplateEditor.route &&
            // The analysis under it may not be saved yet, and the way back to the workout would close it.
            !(currentRoute == Screen.DuoCompare.route && isWorkoutRunning) &&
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
    val isVideoScreen = currentRoute.startsWith("bar_path_capture") || currentRoute == Screen.DuoCompare.route
    val isNight = LocalManga.current.isNight || isVideoScreen
    SystemBars(night = isNight, darkNavigationBar = isNight || showBottomBar)

    Scaffold(
        containerColor = if (isNight) MangaNight.paper else LocalManga.current.paper,
        bottomBar = {
            if (showBottomBar) Column {
                workout.running?.let { RunningWorkoutBar(it, onOpen = workout.onContinue) }
                ZudonBottomBar(currentRoute = currentRoute) { tab ->
                    // A workout screen doesn't wait behind a tab: the bar opens it again, and there would be two.
                    val canWait = !navController.hasWorkoutScreen()
                    navController.navigate(tab.route) {
                        popUpTo(Screen.Home.route) { saveState = canWait }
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
                    onOpenLevels = { navController.navigate(Screen.Levels.route) },
                    onOpenBuiltIn = { key -> navController.navigate(Screen.BuiltInProgram.createRoute(key)) },
                    onOpenPrograms = { navController.navigate(Screen.Programs.route) },
                    programCard = { TodayProgramCard(onStart = workout::startDay, isMainAction = !isWorkoutRunning) },
                    isWorkoutRunning = isWorkoutRunning,
                    clipsLine = { PendingClipsLine(onOpenClip = { clip -> navController.openClip(clip, fromHome = true) }) }
                )
            }

            composable(Screen.Week.route) {
                com.zudon.app.presentation.screens.week.WeekScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.Levels.route) { LevelsScreen(onBack = { navController.popBackStack() }) }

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

            composable(route = Screen.OpeningExample.route, arguments = listOf(navArgument("kind") { type = NavType.StringType })) {
                OpeningExampleScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.WorkoutLanding.route) {
                WorkoutLandingScreen(
                    onStartEmpty = { workout.start(Screen.ActiveWorkout.createRoute()) },
                    onStartTemplate = { templateId -> workout.start(Screen.ActiveWorkout.createRoute(templateId = templateId)) },
                    onRepeat = { sessionId -> workout.start(Screen.ActiveWorkout.createRoute(repeatSessionId = sessionId)) },
                    onEditTemplate = { templateId -> navController.navigate(Screen.TemplateEditor.createRoute(templateId)) },
                    onOpenPrograms = { navController.navigate(Screen.Programs.route) },
                    programCard = { TodayProgramCard(onStart = workout::startDay, isMainAction = !isWorkoutRunning) },
                    isWorkoutRunning = isWorkoutRunning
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
                    onEditDay = { templateId -> navController.navigate(Screen.TemplateEditor.createRoute(templateId, programDay = true)) },
                    todayCard = { TodayProgramCard(onStart = workout::startDay, isMainAction = true, showsProgramName = false) }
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
                    onThrownAway = { if (navController.currentDestination?.route == Screen.ActiveWorkout.route) navController.popBackStack() },
                    onMinimise = navController::minimiseWorkout,
                    onRecordBarPath = { exerciseId, setIndex, set -> navController.filmSet(exerciseId, setIndex, set) },
                    onOpenExercisePage = { exerciseId -> navController.navigate(Screen.ExerciseDetail.createRoute(exerciseId)) },
                    onOpenClip = { exerciseId, setIndex, set -> navController.filmSet(exerciseId, setIndex, set, clipFile = set.clip?.fileName) },
                    onFilmRow = { row, setIndex, set -> navController.filmSet(row.exerciseId, setIndex, set, row.key) },
                    onOpenAnalysis = { analysisId -> navController.navigate(Screen.BarPathCapture.createOpenRoute(analysisId)) }
                )
            }

            barPathCapture(navController)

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
                    onBack = { navController.popBackStack() },
                    onDeleted = { navController.popBackStack() },
                    onOpenAnalysis = { analysisId -> navController.navigate(Screen.BarPathCapture.createOpenRoute(analysisId)) },
                    onCompareAnalysis = { analysisId ->
                        navController.navigate(Screen.BarPathCapture.createOpenRoute(analysisId, openDuo = true))
                    },
                    onOpenBodyMeasurements = { navController.navigate(Screen.BodyMeasurements.route) },
                    onOpenClip = { clip -> navController.openClip(clip) }
                )
            }

            // At once: the hit starts with the page.
            composable(Screen.NewStage.route, enterTransition = { EnterTransition.None }) { entry ->
                val from = stageNamed(entry.arguments?.getString("from"))
                val to = stageNamed(entry.arguments?.getString("to"))
                // Null only when Android brings back this page of a version that had other levels.
                if (from == null || to == null) LaunchedEffect(Unit) { navController.popBackStack() }
                else NewStageScreen(
                    StageStep(from, to), onContinue = { navController.popBackStack() }, onAllLevels = { navController.navigate(Screen.Levels.route) }
                )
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
                    onReplayIntro = { navController.navigate(Screen.Onboarding.createRoute(replay = true)) },
                    onShowOpening = { kind -> navController.navigate(Screen.OpeningExample.createRoute(kind)) },
                    onManageCoachMode = { navController.navigate(Screen.CoachSettings.route) },
                    onOpenBodyMeasurements = { navController.navigate(Screen.BodyMeasurements.route) },
                    onOpenRomList = { navController.navigate(Screen.RomList.route) },
                    onOpenLicences = { navController.navigate(Screen.Licences.route) }
                )
            }

            composable(Screen.Licences.route) {
                com.zudon.app.presentation.screens.settings.LicencesScreen(onBack = { navController.popBackStack() })
            }

            composable(Screen.BodyMeasurements.route) {
                com.zudon.app.presentation.screens.body.BodyMeasurementsScreen(
                    onBack = { navController.popBackStack() }, onMeasuring = { isMeasuringBody = it }
                )
            }

            composable(Screen.RomList.route) {
                com.zudon.app.presentation.screens.exercises.RomListScreen(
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
                    onBack = { navController.popBackStack() },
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

    // Over everything, the bottom bar too.
    GoFlash(isAllowed = !isVideoScreen)
    RestoreOffer()
}

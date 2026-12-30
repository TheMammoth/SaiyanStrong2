package com.zudon.app.presentation.navigation

import android.net.Uri
import com.zudon.app.domain.model.PendingClip
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.util.SetPlace
import com.zudon.app.domain.util.StageStep

sealed class Screen(val route: String) {
    data object Onboarding : Screen("onboarding?replay={replay}") {
        fun createRoute(replay: Boolean = false) = "onboarding?replay=$replay"
    }
    data object Home           : Screen("home")
    data object WorkoutLanding : Screen("workout_landing")
    data object ActiveWorkout  : Screen("workout?templateId={templateId}&repeatSessionId={repeatSessionId}&programDayId={programDayId}") {
        /**
         * [programDayId] = the program day [templateId] belongs to; -1 = not from a program. [repeatSessionId] = the finished workout
         * to do again; -1 = none.
         */
        fun createRoute(templateId: Long = -1L, repeatSessionId: Long = -1L, programDayId: Long = -1L) =
            "workout?templateId=$templateId&repeatSessionId=$repeatSessionId&programDayId=$programDayId"
    }
    data object TemplateEditor : Screen("template_editor?templateId={templateId}&programDay={programDay}") {
        /** null = a new template. [programDay] = it's a day of a program. */
        fun createRoute(templateId: Long?, programDay: Boolean = false) =
            "template_editor?templateId=${templateId ?: -1L}&programDay=$programDay"
    }
    data object Programs : Screen("programs")
    data object BuiltInProgram : Screen("built_in_program/{key}") {
        fun createRoute(key: String) = "built_in_program/$key"
    }
    data object ProgramEditor : Screen("program_editor/{programId}") {
        fun createRoute(programId: Long) = "program_editor/$programId"
    }
    data object SessionComplete: Screen("session_complete/{sessionId}?finished={finished}") {
        /** [isJustFinished] = right after the workout; else it's opened from the history. */
        fun createRoute(sessionId: Long, isJustFinished: Boolean = false) = "session_complete/$sessionId?finished=$isJustFinished"
    }
    data object NewStage : Screen("new_stage/{from}/{to}") {
        fun createRoute(step: StageStep) = "new_stage/${step.from.name}/${step.to.name}"
    }
    /** The same page once more, from the page with all levels. Nothing is saved. */
    data object LevelReplay : Screen("level_replay/{from}/{to}") {
        fun createRoute(step: StageStep) = "level_replay/${step.from.name}/${step.to.name}"
    }
    /** All levels, and how far it is to the next one. */
    data object Levels : Screen("levels")
    data object History        : Screen("history")
    data object ExerciseDetail : Screen("exercise/{exerciseId}") {
        fun createRoute(exerciseId: Int) = "exercise/$exerciseId"
    }
    data object Exercises : Screen("exercises")
    data object Settings  : Screen("settings")
    data object CoachSettings : Screen("coach_settings")
    data object BodyMeasurements : Screen("body_measurements")
    data object RomList : Screen("rom_list")
    data object Licences : Screen("licences")
    data object CoachDashboard : Screen("coach_dashboard")
    data object AthleteDetail : Screen("athlete/{athleteId}") {
        fun createRoute(athleteId: String) = "athlete/$athleteId"
    }
    data object BarPathCapture : Screen(
        "bar_path_capture?exerciseId={exerciseId}&setLogId={setLogId}&weightKg={weightKg}" +
            "&reps={reps}&rpe={rpe}&setIndex={setIndex}&setPlace={setPlace}&setType={setType}&analysisId={analysisId}&duo={duo}&styleId={styleId}&rowKey={rowKey}&clipFile={clipFile}&fromHome={fromHome}"
    ) {
        /** From a set in the active workout (not saved yet — identified by its index; [place] also says its number). [rowKey] = it isn't ticked, STOP does that. */
        fun createWorkoutRoute(
            exerciseId: Int, place: SetPlace, weightKg: Double, reps: Int, rpe: Float?, setType: String, styleId: Long?, rowKey: String? = null,
            /** Its video that isn't analysed yet, instead of the camera. */
            clipFile: String? = null
        ) =
            "bar_path_capture?exerciseId=$exerciseId&setLogId=-1&weightKg=${weightKg.toFloat()}" +
                "&reps=$reps&rpe=${rpe ?: -1f}&setIndex=${place.index}&setPlace=${place.toRoute()}&setType=$setType&analysisId=-1&styleId=${styleId ?: 0L}" +
                rowKey?.let { "&rowKey=${Uri.encode(it)}" }.orEmpty() + clipFile?.let { "&clipFile=${Uri.encode(it)}" }.orEmpty()

        /** A video of a finished workout that isn't analysed yet; [fromHome] = after it the next one. */
        fun createClipRoute(clip: PendingClip, fromHome: Boolean = false) =
            "bar_path_capture?exerciseId=${clip.exerciseId}&setLogId=${clip.setLogId ?: -1L}&weightKg=-1&styleId=-1" +
                "&clipFile=${Uri.encode(clip.clip.fileName)}&fromHome=$fromHome"

        /** Opens a saved analysis (its set's thumbnail); [openDuo] shows the Duo picker on top.
         * [place] = its set in the running workout, which isn't in the database yet. */
        fun createOpenRoute(analysisId: Long, openDuo: Boolean = false, place: SetPlace? = null) =
            "bar_path_capture?exerciseId=-1&setLogId=-1&weightKg=-1&analysisId=$analysisId&duo=$openDuo" +
                place?.let { "&setPlace=${it.toRoute()}&setType=${it.type.name}" }.orEmpty()

        /** Standalone — no set, no weight known yet. [styleId] = a style, 0 = none, -1 = by rep count. */
        fun createStandaloneRoute(exerciseId: Int, styleId: Long = -1L) =
            "bar_path_capture?exerciseId=$exerciseId&setLogId=-1&weightKg=-1&styleId=$styleId"
    }

    /** Duo mode: clip A comes from the result screen; [analysisB] -1 = the same clip (rep vs rep),
     * [repB] -1 = that analysis's best rep. */
    data object DuoCompare : Screen("duo/{analysisB}/{repA}/{repB}") {
        fun createRoute(analysisB: Long, repA: Int, repB: Int) = "duo/$analysisB/$repA/$repB"
    }

    data object Week : Screen("week")
    data object Recaps : Screen("recaps")
    data object Recap : Screen("recap/{kind}/{startMs}") {
        fun createRoute(kind: String, startMs: Long) = "recap/$kind/$startMs"
    }

    /** From Settings: the opening of a recap with example numbers. */
    data object OpeningExample : Screen("recap_example/{kind}") {
        fun createRoute(kind: RecapKind) = "recap_example/${kind.name}"
    }

    data object BiomechanicsSelection : Screen("biomechanics")
    data object CustomProportions : Screen("biomechanics_custom/{lift}?from={from}") {
        /** [lift] = the one he starts with. [from] = the man whose lengths he starts with, null = the saved own ones. */
        fun createRoute(lift: String, from: String? = null) = "biomechanics_custom/$lift" + from?.let { "?from=$it" }.orEmpty()
    }
    data object BiomechanicsLiftSelector : Screen("biomechanics_lift/{archetype}/{lift}") {
        /** [lift] = the one of the cards, already picked. */
        fun createRoute(archetype: String, lift: String) = "biomechanics_lift/$archetype/$lift"
    }
    data object BiomechanicsVisualizer : Screen("biomechanics_visualizer/{archetype}/{lift}") {
        fun createRoute(archetype: String, lift: String) = "biomechanics_visualizer/$archetype/$lift"
    }
    data object BiomechanicsCompare : Screen("biomechanics_compare/{archetypes}/{lift}") {
        /** [archetypes] is a comma-separated enum-name list (2 for the visualizer's "Compare
         * with another build", 4 for selection's "Compare all four"). */
        fun createRoute(archetypes: List<String>, lift: String) =
            "biomechanics_compare/${archetypes.joinToString(",")}/$lift"
    }
}

/** Saved-state keys the bar-path screen writes onto the active workout's back-stack entry. */
const val BAR_PATH_LINK_KEY = "bar_path_link"
const val BAR_PATH_REPS_KEY = "bar_path_reps"

package com.zudon.app.presentation.screens.barpath

import androidx.lifecycle.SavedStateHandle
import com.zudon.app.domain.model.ArmRuler
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.domain.util.PhoneTilt
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.util.SetPlace
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * What every part of the bar-path flow shares: the screen state, the set the video belongs to and the
 * numbers behind the results. Owned by [BarPathCaptureViewModel].
 */
internal class BarPathSession(private val savedStateHandle: SavedStateHandle) {

    val uiState = MutableStateFlow(BarPathCaptureUiState())

    private val openedWithId: Int = savedStateHandle.get<Int>("exerciseId") ?: -1
    /** The lift; for a reopened result it comes from the saved analysis. */
    var exerciseId: Int = openedWithId
    /** The lift picked on the check screen instead of the one the screen was opened with. */
    var changedLift: ChangedLift? = null
        private set
    val setLogId: Long = savedStateHandle.get<Long>("setLogId") ?: -1L
    /** Weight and reps of the set the analysis belongs to (route args, or read from the logged set). */
    var knownWeightKg: Double = (savedStateHandle.get<Float>("weightKg") ?: -1f).toDouble()
    var knownReps: Int = savedStateHandle.get<Int>("reps") ?: -1
    var knownRpe: Float? = savedStateHandle.get<Float>("rpe")?.takeIf { it > 0f }
    /** Route: a style id, "no style" or "by reps". For a set that exists it's that set's own style. */
    var routeStyleId: Long = savedStateHandle.get<Long>("styleId") ?: LiftStyle.AUTO_ID
        private set
    var knownStyleId: Long? = routeStyleId.takeIf { it > 0L }
    /** Active workout: index of the (not yet saved) set in its exercise. */
    val workoutSetIndex: Int = savedStateHandle.get<Int>("setIndex") ?: -1
    /** Active workout: the row of a set that isn't ticked yet; STOP ticks it. */
    private val rowKey: String? = savedStateHandle.get<String>("rowKey")?.takeIf { it.isNotEmpty() }
    /** Also kept when Android closes the app. */
    var isTicked: Boolean
        get() = rowKey == null || savedStateHandle.get<Boolean>("isTicked") == true
        set(value) { savedStateHandle["isTicked"] = value }
    val openAnalysisId: Long = savedStateHandle.get<Long>("analysisId") ?: -1L
    val initialSetType: SetType = SetType.fromName(savedStateHandle.get<String>("setType"))
    /** Among the sets of its exercise, for its number ("Set n/N"). A video without a set is the only one. */
    var setPlace: SetPlace = SetPlace.fromRoute(savedStateHandle.get<String>("setPlace")) ?: SetPlace(listOf(initialSetType), 0)
    /** The set of a reopened result; null = it has none. */
    var openedSetId: Long? = null
    /** Id of the saved analysis (reopened, or after SAVE) — what DELETE removes. */
    var savedAnalysisId: Long = openAnalysisId

    /** From a set in the active workout (the set isn't in the database until the workout is saved). */
    val isWorkoutSet: Boolean = workoutSetIndex >= 0
    /** The file of a video that was kept for later; null = the screen was opened for another reason. */
    val clipFile: String? = savedStateHandle.get<String>("clipFile")?.takeIf { it.isNotEmpty() }
    val isClip: Boolean = clipFile != null
    /** Opened from the list on Home. */
    val isFromHome: Boolean = savedStateHandle.get<Boolean>("fromHome") == true
    /** When that video was filmed. */
    var filmedMs: Long? = null
    /** When the saved set was done that is filmed or analysed now. */
    var loggedSetMs: Long? = null
    /** From a saved set (History). */
    val isLoggedSet: Boolean = setLogId > 0L && !isWorkoutSet
    /** Opening a saved result. */
    val isReopen: Boolean = openAnalysisId > 0L

    /** No set yet — a gallery video from the Home card, or one whose set is gone. Saving creates its set. */
    val isStandalone: Boolean = !isWorkoutSet && !isLoggedSet && !isReopen

    /** Load (kg) of the current results — sent with a Coach summary request. */
    var resultsMassKg: Double = 0.0
    /** Scale of the analysis on screen (for the debug CSV export). */
    var resultsMetersPerPixel: Double = 0.0
    /** A reopened analysis' save time ("vs last time" looks only at earlier sets). */
    var openedCreatedAtMs: Long = Long.MAX_VALUE
    /** Rep indices with a Coach summary request in flight (or already failed this session). */
    val coachSummaryRequested = mutableSetOf<Int>()

    /** Another lift for a video without a set; its style starts again at "by reps". Also kept when Android closes the app. */
    fun changeLift(newExerciseId: Int) {
        exerciseId = newExerciseId
        routeStyleId = LiftStyle.AUTO_ID
        changedLift = ChangedLift(openedWithId, newExerciseId)
        savedStateHandle["exerciseId"] = newExerciseId
        savedStateHandle["styleId"] = LiftStyle.AUTO_ID
    }

    /** The style of the set on screen; a gallery video follows the choice on the confirm screen. */
    fun styleIdFor(reps: Int): Long? {
        if (!isStandalone) return knownStyleId
        val state = uiState.value
        return when (state.styleChoice) {
            LiftStyle.AUTO_ID -> LiftStyle.forReps(state.liftStyles, reps)?.id
            LiftStyle.NONE_ID -> null
            else -> state.styleChoice
        }
    }
}

/** What the numbers are worked out with, next to the track. */
internal data class AnalysisRequest(
    val metersPerPixel: Double,
    val massKg: Double,
    /** From the checked outline; a reopened track brings its own. */
    val tilt: PlateTilt? = null,
    val phoneLean: PhoneTilt? = null,
    /** The app wasn't sure about the plate; null = what the track says. */
    val plateUnsure: Boolean? = null,
    /** The arm gave the scale; null = what the track says. */
    val ruler: ArmRuler? = null,
)

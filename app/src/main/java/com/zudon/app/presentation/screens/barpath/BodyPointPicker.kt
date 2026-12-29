package com.zudon.app.presentation.screens.barpath

import com.zudon.app.domain.model.ArmRuler
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.repository.LiftStyleRepository
import com.zudon.app.domain.usecase.GetBodyFilmUseCase
import com.zudon.app.domain.util.BodyScale
import com.zudon.app.domain.util.TapRefusal
import com.zudon.app.presentation.screens.workout.kgText
import com.zudon.app.util.barpath.PlateFrameReader
import com.zudon.app.util.barpath.beltMark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pull-ups, chin-ups and dips: from the picture with straight arms to the numbers. What [BarPathPlatePicker] is for a plate. */
internal class BodyPointPicker(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val reader: PlateFrameReader,
    private val getBodyFilm: GetBodyFilmUseCase,
    private val trackingRunner: BarPathTrackingRunner,
    private val analyzer: BarPathAnalyzer,
    private val liftStyleRepository: LiftStyleRepository,
) {
    private val _uiState = session.uiState
    private var job: Job? = null

    /** The finished track of the belt behind "Is this right?". */
    private var followed: List<BarPathSample> = emptyList()

    suspend fun kindOf(exerciseId: Int): FilmKind = try {
        getBodyFilm.kindOf(exerciseId)
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        FilmKind.PLATE
    }

    /** How the lift on screen is filmed, and what is known about his body. */
    suspend fun load() {
        val exerciseId = session.exerciseId
        val kind = kindOf(exerciseId)
        val arm = if (kind.isBody) getBodyFilm.arm() else null
        val styles = if (kind.isBody) getBodyFilm.stylesOf(exerciseId) else emptyList()
        val bodyweight = if (kind.isBody && session.isStandalone) getBodyFilm.lastBodyweightKg()?.takeIf { it > 0 }?.kgText() else null
        if (exerciseId != session.exerciseId) return // another one was picked meanwhile
        _uiState.update {
            val filledIn = bodyweight.takeIf { _ -> it.weightKgInput.isBlank() }
            it.copy(
                filmKind = kind, weightKgInput = filledIn ?: it.weightKgInput,
                bodyCheck = it.bodyCheck.with(arm).copy(styles = styles, filledInKg = filledIn ?: it.bodyCheck.filledInKg)
            )
        }
    }

    /** PLAYER: he paused at [pausedAtMs] with straight arms. */
    fun onUsePicture(pausedAtMs: Long) {
        val state = _uiState.value
        val videoPath = state.videoPath ?: return
        if (state.isReadingPicture) return
        val atMs = pausedAtMs.coerceIn(state.trimStartMs, if (state.trimEndMs > 0) state.trimEndMs else Long.MAX_VALUE)
        _uiState.update { it.copy(isReadingPicture = true, errorMessage = null) }
        job?.cancel()
        job = scope.launch(Dispatchers.Default) {
            val taps = try {
                // The time of the frame the follower will read, so both work on the same one.
                val frameMs = reader.tapped(videoPath, atMs, state.trimStartMs).timestampMs
                reader.pictures(videoPath, listOf(frameMs)) { _, image -> image }.firstOrNull()?.let { BodyTaps(it, frameMs, state.phoneLeanAt(frameMs)) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                null
            }
            // Reading can't be stopped halfway: after [reset] the picture is thrown away here.
            _uiState.update {
                when {
                    !it.isReadingPicture || it.videoPath != videoPath -> it
                    taps == null -> it.copy(isReadingPicture = false, errorMessage = "Couldn't read that picture. Try another one.")
                    else -> it.copy(isReadingPicture = false, step = CaptureStep.TAPS, bodyTaps = taps)
                }
            }
        }
    }

    /** TAPS: a new point, or number [index] was dragged there (video px). */
    fun onPoint(index: Int?, point: BodyPoint) = _uiState.update { state ->
        val taps = state.bodyTaps?.takeIf { state.step == CaptureStep.TAPS } ?: return@update state
        val kind = state.filmKind ?: return@update state
        val points = when {
            index != null && index in taps.points.indices -> taps.points.toMutableList().also { it[index] = point }
            index == null && taps.points.size < BodyScale.pointCount(kind) -> taps.points + point
            else -> return@update state
        }
        val refusal = BodyScale.refusal(points, state.videoWidthPx, state.videoHeightPx, state.knownArmCm)
        if (refusal != null) state.copy(errorMessage = refusal.text)
        else state.copy(errorMessage = null, bodyTaps = taps.copy(points = points))
    }

    /** The last point goes away; before the first one it's back to the video. */
    fun onUndo() = _uiState.update { state ->
        val taps = state.bodyTaps ?: return@update state
        if (taps.points.isEmpty()) state.copy(step = CaptureStep.PLAYER, bodyTaps = null, errorMessage = null)
        else state.copy(bodyTaps = taps.copy(points = taps.points.dropLast(1)), errorMessage = null)
    }

    /** The belt is followed through the trimmed video, from the picture on. */
    fun onFollow() {
        val state = _uiState.value
        val videoPath = state.videoPath ?: return
        val taps = state.bodyTaps?.takeIf { state.step == CaptureStep.TAPS && it.points.size >= BodyScale.NEEDED_POINTS } ?: return
        followed = emptyList()
        _uiState.update {
            it.copy(
                step = CaptureStep.PROCESSING, errorMessage = null, analysisPhase = null, framesProcessed = 0, framesTotal = 0,
                calibrationFrame = taps.picture, followedOutline = null, currentMarks = emptyList()
            )
        }
        trackingRunner.startBody(
            videoPath, state.videoWidthPx, state.videoHeightPx, taps,
            // The frame's time was cut to whole ms; 1 ms later it's still the last frame before it.
            beltMark(taps.points[BodyScale.BELT], BodyScale.firstPxPerCm(taps.points, state.knownArmCm), taps.atMs + 1),
            state.trimStartUs(), state.trimEndUs(), session.changedLift
        )
    }

    /** PROCESSING: the belt was lost and he tapped it on that frame. */
    fun onRetapLost(belt: BodyPoint) {
        val state = _uiState.value
        val points = state.bodyTaps?.points ?: return
        val isWhole = BodyScale.isPatternInPicture(belt, BodyScale.firstPxPerCm(points, state.knownArmCm), state.videoWidthPx, state.videoHeightPx)
        _uiState.update { it.copy(errorMessage = if (isWhole) null else TapRefusal.BELT_CUT_OFF.text) }
        if (isWhole) trackingRunner.retapBelt(belt)
    }

    /** The whole video is tracked. */
    fun onFollowed(st: SetTrackState) {
        followed = st.samples
        _uiState.update { it.copy(step = CaptureStep.BODY_CHECK, errorMessage = null) }
    }

    fun onArmChanged(text: String) = _uiState.update { it.copy(bodyCheck = it.bodyCheck.copy(armInput = text), errorMessage = null) }

    /** The style of this set, for its name and its grip width; an old set may have a removed one. */
    fun style(): LiftStyle? = session.styleIdFor(session.knownReps.coerceAtLeast(1))
        ?.let { id -> _uiState.value.bodyCheck.styles.firstOrNull { it.id == id } }

    /** "Save it in …": the tapped width becomes the one of the style. */
    fun onSaveGrip() {
        val style = style() ?: return
        val gripCm = _uiState.value.tappedGripCm() ?: return
        scope.launch {
            val isSaved = try {
                liftStyleRepository.save(style.copy(gripWidthCm = gripCm.toDouble()))
                true
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                false
            }
            if (isSaved) load() else _uiState.update { it.copy(errorMessage = "Couldn't save the grip width. Try again.") }
        }
    }

    /** BODY_CHECK → the numbers: the arm sets the scale, the belt gives the movement. Also for a result that gets another exercise. */
    fun onConfirm() {
        val state = _uiState.value
        val kind = state.filmKind ?: return
        val taps = state.bodyTaps ?: return
        val armCm = state.bodyCheck.armCm
        val massKg = if (session.isStandalone) state.weightKgInput.toDoubleOrNull() else session.knownWeightKg.coerceAtLeast(0.0)
        val problem = when {
            armCm == null -> "Enter the length of your arm in cm (30–110)."
            massKg == null || session.isStandalone && massKg <= 0.0 -> "Enter the weight with your body in this video (kg)."
            else -> null
        }
        if (armCm == null || massKg == null || problem != null) {
            _uiState.update { it.copy(step = CaptureStep.BODY_CHECK, errorMessage = problem) }
            return
        }
        val metersPerPixel = bodyMetersPerPixel(taps, kind, armCm, style(), state.bodyCheck.known)
        _uiState.update { it.copy(step = CaptureStep.PROCESSING, errorMessage = null, analysisPhase = AnalysisPhase.FINDING_REPS) }
        job?.cancel()
        job = scope.launch {
            val filmedMs = session.filmedMs ?: session.loggedSetMs ?: System.currentTimeMillis()
            val powerKg = try {
                getBodyFilm.powerKg(session.exerciseId, massKg, filmedMs)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                massKg
            }
            analyzer.runAnalysis(
                AnalysisRequest(metersPerPixel, massKg, phoneLean = taps.phoneLean, plateUnsure = false, ruler = ArmRuler(armCm, powerKg)), followed
            )
        }
    }

    /** "Tap again" on a result: the picture and the taps are done again. */
    fun onTapAgain() {
        if (_uiState.value.isReopened || _uiState.value.isSaved) return
        trackingRunner.clear()
        reset()
        _uiState.update { it.startedOver(it.filmKind ?: return) }
    }

    /** Only the numbers of a saved result are on this phone; its track file, which says what the ruler was, isn't. */
    fun onNumbersShown() {
        scope.launch {
            if (kindOf(session.exerciseId).isBody) _uiState.update { it.copy(confidence = it.confidence?.copy(armIsRuler = true)) }
        }
    }

    private val BarPathCaptureUiState.knownArmCm: Double? get() = bodyCheck.known?.body?.armCm

    /** Forgets the picture and its taps (back to the video, another video, another range). */
    fun reset() {
        job?.cancel()
        followed = emptyList()
        _uiState.update { it.copy(isReadingPicture = false, bodyTaps = null) }
    }
}

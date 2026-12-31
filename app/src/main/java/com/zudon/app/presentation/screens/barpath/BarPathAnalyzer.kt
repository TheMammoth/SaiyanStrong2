package com.zudon.app.presentation.screens.barpath

import com.zudon.app.BuildConfig
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.RepMetrics
import com.zudon.app.domain.repository.ExerciseRepository
import com.zudon.app.domain.usecase.AnalyzeBarPathUseCase
import com.zudon.app.domain.usecase.AnalyzeVideoSetUseCase
import com.zudon.app.domain.usecase.GetRomBookUseCase
import com.zudon.app.domain.util.FilterTable
import com.zudon.app.domain.util.MeasurementConfidence
import com.zudon.app.domain.util.MeasurementConfidenceCalculator
import com.zudon.app.domain.util.RomCheck
import com.zudon.app.domain.util.RomWarning
import com.zudon.app.domain.util.isBarInFront
import com.zudon.app.util.barpath.scaleLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val NO_BODY_REPS = "No reps found. Your belt has to rise at least 10 cm. Is the arm length right?"

/** Turns a finished track into the numbers on the result screen. */
internal class BarPathAnalyzer(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
    private val analyzeBarPathUseCase: AnalyzeBarPathUseCase,
    private val getRomBookUseCase: GetRomBookUseCase,
    private val exerciseRepository: ExerciseRepository,
    private val saver: BarPathResultSaver,
    /** The result of a new or reopened analysis is on screen. */
    private val onShown: () -> Unit,
) {
    private val _uiState = session.uiState
    private var job: Job? = null

    /** Everything worked out from one track at one scale. */
    class Outcome(
        val request: AnalysisRequest,
        val samples: List<BarPathSample>,
        val reps: List<RepResult>,
        val confidence: MeasurementConfidence,
        val romWarning: RomWarning?,
        /** The video it was worked out from. */
        val videoPath: String?,
        /** Debug app only. */
        val filterTable: FilterTable? = null,
    ) {
        /** The best rep (highest mean velocity) is shown until another one is chosen, and is the one saved. */
        val best: RepResult = reps.maxBy { it.analysis.meanConcentricVelocityMs }
        val repMeans: List<Double> = reps.map { it.analysis.meanConcentricVelocityMs }
    }

    /** Track → metres → reps → per-rep metrics (+ power), then RESULTS. */
    fun runAnalysis(request: AnalysisRequest, trackedSamples: List<BarPathSample>) {
        _uiState.update { it.copy(analysisPhase = AnalysisPhase.FINDING_REPS) }
        val state = _uiState.value
        job?.cancel()
        job = scope.launch(Dispatchers.Default) {
            val outcome = compute(request, trackedSamples, state)
            ensureActive()
            if (outcome == null) {
                session.resultsMassKg = request.massKg
                session.resultsMetersPerPixel = request.metersPerPixel
                updateFor(state.videoPath) {
                    val isBody = (request.ruler ?: trackedSamples.firstOrNull()?.ruler) != null
                    it.copy(
                        step = if (it.isReopened) CaptureStep.ERROR else if (isBody) CaptureStep.BODY_CHECK else CaptureStep.SCALE, analysisPhase = null,
                        errorMessage = if (isBody) NO_BODY_REPS
                        else "No reps found. The bar has to rise at least 10 cm. Is the line on the plate in all three pictures?"
                    )
                }
                return@launch
            }
            show(outcome, corrected = false)
            onShown()
        }
    }

    /** The user goes on with another video. */
    fun cancel() {
        job?.cancel()
    }

    /** The maths can't be stopped halfway: what comes after [cancel] must not land on the next video. */
    private fun updateFor(videoPath: String?, change: (BarPathCaptureUiState) -> BarPathCaptureUiState) =
        _uiState.update { if (it.videoPath == videoPath) change(it) else it }

    /** The numbers for [trackedSamples] at the request's scale; null when no reps are found. Changes nothing on screen
     * but the progress. [state] = the screen when it started. */
    suspend fun compute(
        request: AnalysisRequest, trackedSamples: List<BarPathSample>, state: BarPathCaptureUiState = _uiState.value
    ): Outcome? {
        val mPerPx = request.metersPerPixel
        // Impossible jumps (> 3 m/s) become LOST before any smoothing — used for the maths AND the overlay.
        val track = trackedSamples.map {
            it.copy(
                plateTilt = request.tilt ?: it.plateTilt, phoneLean = request.phoneLean ?: it.phoneLean,
                plateUnsure = request.plateUnsure ?: it.plateUnsure, ruler = request.ruler ?: it.ruler
            )
        }
        val samples = runCatching { analyzeVideoSetUseCase.cleanTrack(track, mPerPx) }.getOrDefault(track)
        // A body lift: his own body moves too, and that is what the power is about. A reopened track brings the same weight.
        val powerKg = track.firstOrNull()?.ruler?.powerKg ?: request.massKg
        // Metres + uniform grid + SG → reps found in the track → per-rep metrics (+ power).
        val reps = runCatching {
            analyzeVideoSetUseCase.execute(samples, metersPerPixel = mPerPx, massKg = powerKg).also {
                updateFor(state.videoPath) { it.copy(analysisPhase = AnalysisPhase.CALCULATING) }
            }.map { rep ->
                val m = rep.analysis.metrics!!
                val frames = analyzeBarPathUseCase.trackFrames(samples, 1.0 / mPerPx, m.liftOffMs, m.concentricEndMs)
                    .map { it.copy(velocityMps = seriesAt(m.series, it.timestampMs).velocityMs) }
                RepResult(rep.index, rep.analysis, frames)
            }
        }.getOrNull()
        if (reps.isNullOrEmpty()) return null
        val metrics = reps.mapNotNull { it.analysis.metrics }
        val (confidence, warning) = judge(samples, metrics, mPerPx, state)
        val filterTable = if (BuildConfig.DEBUG) runCatching { analyzeVideoSetUseCase.compareFilters(samples, mPerPx) }.getOrNull() else null
        return Outcome(request, samples, reps, confidence, warning, state.videoPath, filterTable)
    }

    /** How far the numbers can be trusted; a ROM that doesn't fit the exercise counts too. */
    private suspend fun judge(
        samples: List<BarPathSample>, metrics: List<RepMetrics>, metersPerPixel: Double, state: BarPathCaptureUiState
    ): Pair<MeasurementConfidence, RomWarning?> {
        val measured = MeasurementConfidenceCalculator.compute(samples, metrics, state.videoWidthPx, state.videoHeightPx, metersPerPixel)
        return RomCheck.judge(measured, metrics.map { it.romCm }, usualRomCm(metrics.size))
    }

    /** The result on screen belongs to another exercise now. Its own numbers stay, what they are compared with is new. */
    suspend fun onExerciseChanged() {
        val state = _uiState.value
        val metrics = state.repResults.mapNotNull { it.analysis.metrics }
        if (metrics.isEmpty()) return
        // Without the track there is nothing to judge again: what was saved stays.
        val (confidence, warning) = if (state.isVideoMissing) state.confidence to null
        else withContext(Dispatchers.Default) { judge(state.trackedSamples, metrics, session.resultsMetersPerPixel, state) }
        session.coachSummaryRequested.clear()
        updateFor(state.videoPath) {
            it.copy(confidence = confidence, romWarning = warning, changeVsLastTime = null, coachSummaries = emptyMap())
        }
        val repMeans = state.repResults.map { it.analysis.meanConcentricVelocityMs }
        if (!state.isReopened) saver.checkPr()
        refreshResultLabel()
        if (state.isVideoMissing) return // only the best rep is known, not the first one
        saver.applyVelocityLoss(repMeans, quiet = true)
        saver.refreshChangeVsLastTime(repMeans.first())
    }

    /** Puts [outcome] on the result screen. [corrected] = the plate size of the result on screen was fixed. */
    suspend fun show(outcome: Outcome, corrected: Boolean) {
        val reps = outcome.reps
        val best = outcome.best
        session.resultsMassKg = outcome.request.massKg
        session.resultsMetersPerPixel = outcome.request.metersPerPixel
        session.coachSummaryRequested.clear()
        updateFor(outcome.videoPath) {
            // Asks once whether the logged set should take the video's rep count.
            val askReps = !it.isReopened && (session.isWorkoutSet || session.isLoggedSet) && session.knownReps > 0 &&
                reps.size != session.knownReps && !(corrected && reps.size == it.repResults.size)
            it.copy(
                step = CaptureStep.RESULTS, repResults = reps, analysisPhase = null, errorMessage = null,
                confidence = outcome.confidence, romWarning = outcome.romWarning,
                hasWeight = (outcome.samples.firstOrNull()?.ruler?.powerKg ?: outcome.request.massKg) > 0.0,
                scaleLabel = scaleLabel(outcome.request.metersPerPixel), metersPerPixel = outcome.request.metersPerPixel,
                analysis = best.analysis, trackedFrames = best.trackedFrames, trackedSamples = outcome.samples,
                filterTable = outcome.filterTable,
                coachSummaries = emptyMap(), changeVsLastTime = null,
                repMismatch = if (askReps) reps.size to session.knownReps else null
            )
        }
        if (!_uiState.value.isReopened) saver.refreshPr()
        refreshResultLabel()
        saver.applyVelocityLoss(outcome.repMeans, quiet = corrected)
        saver.refreshChangeVsLastTime(outcome.repMeans.first())
    }

    private suspend fun usualRomCm(reps: Int): Double? = runCatching {
        getRomBookUseCase.execute().first().usualRomCm(
            session.exerciseId, session.styleIdFor(reps),
            beforeMs = if (_uiState.value.isReopened) session.openedCreatedAtMs else session.filmedMs ?: Long.MAX_VALUE
        )
    }.getOrNull()

    /** The label of the result video. */
    fun refreshResultLabel() {
        scope.launch {
            val exerciseId = session.exerciseId
            val lift = runCatching { exerciseRepository.getExerciseById(exerciseId).firstOrNull()?.name }.getOrNull() ?: "Lift"
            val state = _uiState.value
            val reps = if (session.knownReps > 0) session.knownReps else state.repResults.size
            _uiState.update {
                it.copy(
                    liftName = lift, isBarInFront = isBarInFront(exerciseId),
                    resultLabel = resultLabel(lift, session.setPlace.withType(state.setType), session.resultsMassKg, reps)
                )
            }
        }
    }
}

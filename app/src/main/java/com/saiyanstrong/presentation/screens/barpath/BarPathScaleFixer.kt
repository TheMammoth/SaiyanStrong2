package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.model.BarPathSample
import com.saiyanstrong.domain.model.RepMetrics
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.util.MeasurementConfidenceCalculator
import com.saiyanstrong.domain.util.VelocityLoss
import com.saiyanstrong.util.barpath.metersPerPixel
import com.saiyanstrong.util.barpath.shiftTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "Fix plate size" on a new or saved result: the pictures with the plate on them, then everything worked out again
 * from the track that's already there. A saved analysis is updated in place.
 */
internal class BarPathScaleFixer(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val platePicker: BarPathPlatePicker,
    private val analyzer: BarPathAnalyzer,
    private val resultStore: BarPathResultStore,
    private val userRepository: UserRepository,
) {
    private val _uiState = session.uiState

    /** What Cancel puts back. */
    private var before: Pair<PlateCheckUi?, String>? = null

    fun onOpen() {
        val state = _uiState.value
        if (state.videoPath == null || state.step != CaptureStep.RESULTS || state.isSaved && !state.isReopened) return
        if (state.plateCheck != null) {
            before = state.plateCheck to state.plateDiameterCm
            _uiState.update { it.copy(step = CaptureStep.FIX_SCALE, errorMessage = null) }
            return
        }
        // A saved result: its outline isn't stored, but its size follows from the scale.
        val at = scaleFrameSample(state.trackedSamples, state.repResults.mapNotNull { it.analysis.metrics }, state.videoWidthPx, state.videoHeightPx)
        val plateCm = state.plateCm()
        val mPerPx = session.resultsMetersPerPixel
        if (at == null || plateCm == null || mPerPx <= 0.0) return
        before = null to state.plateDiameterCm
        _uiState.update { it.copy(step = CaptureStep.FIX_SCALE, errorMessage = null) }
        platePicker.checkSaved(at, knownRadiusPx = plateCm / 100.0 / mPerPx / 2)
    }

    fun onCancel() {
        if (_uiState.value.isFixingScale) return
        val (check, plateCm) = before ?: return
        platePicker.cancel()
        _uiState.update { it.copy(step = CaptureStep.RESULTS, plateCheck = check, plateDiameterCm = plateCm, errorMessage = null) }
    }

    fun onDone() {
        val state = _uiState.value
        if (state.isFixingScale) return
        val check = state.plateCheck
        val plateCm = state.plateCm()
        val error = state.scaleError()
        if (error != null || check == null || plateCm == null) {
            _uiState.update { it.copy(errorMessage = error) }
            return
        }
        _uiState.update { it.copy(isFixingScale = true, errorMessage = null) }
        scope.launch(Dispatchers.Default) {
            try {
                // The camera didn't move, so without a new angle the known one still counts.
                val known = state.trackedSamples.firstOrNull()
                val outline = check.selection
                val request = AnalysisRequest(
                    metersPerPixel(plateDiameterMeters = plateCm / 100.0, diameterPx = outline.longestVideo.toDouble()),
                    session.resultsMassKg, outline.tilt ?: known?.plateTilt, known?.phoneLean, plateUnsure = check.warning != null
                )
                // A new result still has the track as it was before the jump check at the old scale.
                val outcome = analyzer.compute(request, shiftTrack(platePicker.trackedSamples, check.offsetX, check.offsetY))
                if (outcome == null) {
                    fail("No reps found with this size. Is the line on the right plate?")
                    return@launch
                }
                if (state.isReopened && !save(outcome)) {
                    fail("Couldn't save the new size. Try again.")
                    return@launch
                }
                userRepository.setPlateDiameterCm(plateCm)
                // The saved track sits on the plate's centre now: the next time the pictures are read again.
                _uiState.update { it.copy(isFixingScale = false, plateCheck = if (it.isReopened) null else it.plateCheck) }
                analyzer.show(outcome, corrected = true)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                fail("Couldn't work out the new numbers. Try again.")
            }
        }
    }

    private suspend fun save(outcome: BarPathAnalyzer.Outcome): Boolean = resultStore.update(
        id = session.savedAnalysisId, samples = outcome.samples, reps = listOf(outcome.best.analysis), confidence = outcome.confidence,
        metersPerPixel = outcome.request.metersPerPixel, velocityLoss = VelocityLoss.of(outcome.repMeans),
        rep1MeanVelocityMs = outcome.repMeans.first()
    )

    private fun fail(message: String) {
        _uiState.update { it.copy(isFixingScale = false, analysisPhase = null, errorMessage = message) }
    }
}

/**
 * The frame to check the plate on: the scale belongs to the frame that was tapped, so the one before the first
 * lift whose camera position is closest to it. Null when nothing was tracked.
 */
internal fun scaleFrameSample(samples: List<BarPathSample>, reps: List<RepMetrics>, widthPx: Int, heightPx: Int): BarPathSample? {
    val seen = samples.filter { !it.interpolated }
    val liftOffMs = reps.minOfOrNull { it.liftOffMs } ?: Long.MAX_VALUE
    return seen.filter { it.timestampMs <= liftOffMs }.ifEmpty { seen }.minByOrNull { s ->
        s.homography?.let { MeasurementConfidenceCalculator.centreShift(it, widthPx / 2.0, heightPx / 2.0) } ?: 0.0
    }
}

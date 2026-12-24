package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.util.barpath.PlateCircleDetector
import com.saiyanstrong.util.barpath.VideoFrames
import com.saiyanstrong.util.barpath.metersPerPixel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The plate tap and the plate circle on the confirm screen. */
internal class BarPathPlatePicker(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val videoFrames: VideoFrames,
    private val plateCircleDetector: PlateCircleDetector,
    private val trackingRunner: BarPathTrackingRunner,
) {
    private val _uiState = session.uiState

    /**
     * PLAYER — the user paused on a frame with the bar still on the floor and tapped the plate hub
     * at ([videoX],[videoY]) (full-res video px) at playback time [atMs]. Finds the plate around the
     * tap (Hough) and opens the CONFIRM screen (circle + diameter + weight). Nothing is tracked until
     * the user confirms (ANALYZE).
     */
    fun onSegmentTap(videoX: Float, videoY: Float, tappedAtMs: Long) {
        val videoPath = _uiState.value.videoPath ?: return
        val atMs = _uiState.value.let { st ->
            tappedAtMs.coerceIn(st.trimStartMs, if (st.trimEndMs > 0) st.trimEndMs else Long.MAX_VALUE)
        }
        _uiState.update { it.copy(errorMessage = null) }
        scope.launch(Dispatchers.Default) {
            val frame = runCatching { videoFrames.extractFrameAt(videoPath, atMs) }.getOrNull()
            val state = _uiState.value
            // Circle in VIDEO px (the decoded frame can be smaller than a 4K video) — the same space as
            // the tracker's samples, so the label and the metres maths use one metersPerPixel.
            val circle = frame?.let { plateCircleDetector.detect(it, videoX.toDouble(), videoY.toDouble(), state.videoWidthPx) }
            val sel = circle?.toSelection() ?: PlateSelectionUi(
                videoX, videoY, (2 * PlateCircleDetector.DEFAULT_RADIUS_WIDTH_FRACTION * state.videoWidthPx).toFloat(), isCircle = true, found = false
            )
            val candidates = frame?.let { f ->
                plateCircleDetector.detectAll(f, videoX.toDouble(), videoY.toDouble(), state.videoWidthPx).map { it.toSelection() }
            }.orEmpty()
            val mark = PlateMark(TapPoint(videoX, videoY), atMs, sel, _uiState.value.phoneLeanAt(atMs))
            trackingRunner.clear()
            _uiState.update {
                it.copy(
                    step = if (frame != null) CaptureStep.SCALE else CaptureStep.PLAYER,
                    calibrationFrame = frame, scaleCircle = sel, plateCandidates = candidates, currentMarks = listOf(mark), markMs = atMs,
                    errorMessage = if (frame != null) null else "Couldn't read that frame — try another one."
                )
            }
        }
    }

    /** CONFIRM screen for [mark]: its frame, the plate circle (draggable), diameter + weight. */
    fun showConfirm(mark: PlateMark?) {
        val videoPath = _uiState.value.videoPath ?: return
        mark ?: return
        _uiState.update {
            it.copy(step = CaptureStep.SCALE, scaleCircle = it.scaleCircle ?: mark.selection, currentMarks = listOf(mark), markMs = mark.atMs)
        }
        if (_uiState.value.calibrationFrame != null) return
        scope.launch(Dispatchers.Default) {
            val frame = runCatching { videoFrames.extractFrameAt(videoPath, mark.atMs) }.getOrNull()
            _uiState.update { it.copy(calibrationFrame = frame) }
        }
    }

    /** SCALE step — the user moved / resized the outline or picked a detected plate (video px). */
    fun onScaleCircleChanged(selection: PlateSelectionUi) {
        _uiState.update {
            it.copy(
                scaleCircle = selection.copy(
                    diameterVideo = selection.diameterVideo.coerceAtLeast(2 * MIN_SCALE_RADIUS_PX),
                    heightVideo = selection.heightVideo.coerceAtLeast(2 * MIN_SCALE_RADIUS_PX),
                ),
                errorMessage = null,
            )
        }
    }

    /**
     * SCALE step — the user tapped somewhere with no detected plate: look for one around that point
     * on the same frame (no need to go back to the player). Video px.
     */
    fun onScaleRetap(videoX: Float, videoY: Float) {
        val frame = _uiState.value.calibrationFrame ?: return
        scope.launch(Dispatchers.Default) {
            val state = _uiState.value
            val c = plateCircleDetector.detect(frame, videoX.toDouble(), videoY.toDouble(), state.videoWidthPx)
            onScaleCircleChanged(c.toSelection())
        }
    }

    /** SCALE step — restore the outline found at the tap. */
    fun onResetScaleCircle() {
        _uiState.update { st -> st.currentMarks.firstOrNull()?.let { st.copy(scaleCircle = it.selection) } ?: st }
    }

    private companion object {
        /** Smallest radius a dragged scale circle may shrink to (video px). */
        const val MIN_SCALE_RADIUS_PX = 5f
    }
}

package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.util.AutoTrimDetector
import com.saiyanstrong.util.barpath.MotionEnergyScanner
import com.saiyanstrong.util.barpath.VideoFrames
import com.saiyanstrong.util.barpath.VideoTimelineThumbnails
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads the video, its timeline strip and the trim range. */
internal class BarPathVideoLoader(
    private val session: BarPathSession,
    private val scope: CoroutineScope,
    private val videoFrames: VideoFrames,
    private val timelineThumbnails: VideoTimelineThumbnails,
    private val motionEnergyScanner: MotionEnergyScanner,
    private val trackingRunner: BarPathTrackingRunner,
) {
    private val _uiState = session.uiState
    private var thumbnailJob: Job? = null
    private var autoTrimJob: Job? = null

    /** Read the video dimensions + length (fast metadata reads), then the TRIM step (the plate-tap
     * player directly when the length is unknown). The timeline strip loads in the background.
     * [savedStartMs] to [savedEndMs] = the part that was picked before; end 0 = all of it. */
    fun loadVideo(path: String, failureMessage: String, savedStartMs: Long = 0, savedEndMs: Long = 0) {
        trackingRunner.clear() // a new video discards any previous (possibly restored) tracking pass
        thumbnailJob?.cancel()
        autoTrimJob?.cancel()
        _uiState.update { it.copy(isPreparingVideo = true) }
        scope.launch(Dispatchers.Default) {
            val (vw, vh) = runCatching { videoFrames.videoDimensions(path) }.getOrDefault(0 to 0)
            val durationMs = timelineThumbnails.durationMs(path)
            val endMs = if (savedEndMs > 0) savedEndMs.coerceAtMost(durationMs) else durationMs
            val startMs = savedStartMs.coerceIn(0L, (endMs - MIN_TRIM_MS).coerceAtLeast(0L))
            _uiState.update {
                if (vw > 0 && vh > 0) {
                    it.copy(
                        step = if (durationMs > 0) CaptureStep.TRIM else CaptureStep.PLAYER, videoPath = path,
                        videoWidthPx = vw, videoHeightPx = vh, isPreparingVideo = false,
                        videoDurationMs = durationMs, trimStartMs = startMs, trimEndMs = endMs,
                        trimThumbnails = emptyList(), isAutoTrimming = false, autoTrimProgress = 0f, trimMessage = null,
                        currentMarks = emptyList()
                    )
                } else {
                    it.copy(step = CaptureStep.ERROR, isPreparingVideo = false, errorMessage = failureMessage)
                }
            }
            if (vw > 0 && vh > 0 && durationMs > 0) loadThumbnails(path, durationMs)
        }
    }

    private fun loadThumbnails(path: String, durationMs: Long) {
        thumbnailJob = scope.launch(Dispatchers.Default) {
            runCatching {
                timelineThumbnails.extract(path, durationMs) { index, count, bitmap ->
                    _uiState.update { state ->
                        if (state.videoPath != path) return@update state
                        val slots = state.trimThumbnails.takeIf { it.size == count } ?: List(count) { null }
                        state.copy(trimThumbnails = slots.toMutableList().also { it[index] = bitmap })
                    }
                }
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
        }
    }

    /** TRIM — the user dragged a handle (ms). Keeps at least [MIN_TRIM_MS] between the handles. */
    fun onTrimRangeChanged(startMs: Long, endMs: Long) {
        _uiState.update { state ->
            val duration = state.videoDurationMs
            if (duration <= 0) return@update state
            val start = startMs.coerceIn(0L, (duration - MIN_TRIM_MS).coerceAtLeast(0L))
            val end = endMs.coerceIn((start + MIN_TRIM_MS).coerceAtMost(duration), duration)
            state.copy(trimStartMs = start, trimEndMs = end, trimMessage = null)
        }
    }

    /** TRIM — AUTO: quick low-res motion pass; suggests 1 s before the first big movement to 1 s after
     * the last one. Keeps the current range when no clear movement is found. */
    fun onAutoTrim() {
        val state = _uiState.value
        val path = state.videoPath ?: return
        if (state.isAutoTrimming) return
        autoTrimJob?.cancel()
        _uiState.update { it.copy(isAutoTrimming = true, autoTrimProgress = 0f, trimMessage = null) }
        autoTrimJob = scope.launch(Dispatchers.Default) {
            val durationUs = state.videoDurationMs * 1000
            val range = runCatching {
                val samples = motionEnergyScanner.scan(
                    path, state.videoWidthPx, state.videoHeightPx,
                    onProgress = { p -> _uiState.update { it.copy(autoTrimProgress = p) } },
                    durationUs = durationUs
                )
                AutoTrimDetector.suggest(samples, durationUs)
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
            _uiState.update {
                if (it.videoPath != path) it // another video meanwhile
                else if (range != null) {
                    it.copy(
                        isAutoTrimming = false, trimStartMs = range.startUs / 1000,
                        trimEndMs = (range.endUs / 1000).coerceAtMost(it.videoDurationMs)
                    )
                } else {
                    it.copy(isAutoTrimming = false, trimMessage = "No clear movement found — set the range by hand.")
                }
            }
        }
    }

    /** TRIM → the plate-tap player (only frames inside the range). */
    fun onConfirmTrim() {
        autoTrimJob?.cancel()
        _uiState.update { it.copy(step = CaptureStep.PLAYER, isAutoTrimming = false, errorMessage = null) }
    }

    /** PLAYER → back to TRIM to change the range. */
    fun onBackToTrim() {
        if (_uiState.value.videoDurationMs <= 0) return
        trackingRunner.clear()
        _uiState.update { it.copy(step = CaptureStep.TRIM, errorMessage = null, currentMarks = emptyList()) }
    }

    fun cancelJobs() {
        thumbnailJob?.cancel()
        autoTrimJob?.cancel()
    }
}

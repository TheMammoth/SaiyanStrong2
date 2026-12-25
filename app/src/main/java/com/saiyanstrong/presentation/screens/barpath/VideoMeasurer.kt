package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.domain.usecase.AnalyzeVideoSetUseCase
import com.saiyanstrong.domain.usecase.MeasuredVideo
import com.saiyanstrong.domain.util.MeasurementConfidenceCalculator
import com.saiyanstrong.util.barpath.VideoFrames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Works a saved video out again from its track, the way opening it does. Nothing is tracked and nothing is saved. */
class VideoMeasurer @Inject constructor(
    private val resultStore: BarPathResultStore,
    private val videoFrames: VideoFrames,
    private val analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
) {
    /** Null = saved before videos were kept, or its files are gone. */
    suspend fun measure(analysisId: Long): MeasuredVideo? = withContext(Dispatchers.Default) {
        val loaded = resultStore.load(analysisId) ?: return@withContext null
        val videoPath = loaded.record.videoPath ?: return@withContext null
        val metersPerPixel = loaded.record.metersPerPixel ?: return@withContext null
        runCatching {
            val samples = analyzeVideoSetUseCase.cleanTrack(loaded.samples, metersPerPixel)
            val reps = analyzeVideoSetUseCase.execute(samples, metersPerPixel, massKg = loaded.record.massKg ?: 0.0).mapNotNull { it.analysis.metrics }
            if (reps.isEmpty()) return@runCatching null
            val (widthPx, heightPx) = videoFrames.videoDimensions(videoPath)
            MeasuredVideo(MeasurementConfidenceCalculator.compute(samples, reps, widthPx, heightPx, metersPerPixel), reps.map { it.romCm })
        }.getOrNull()
    }
}

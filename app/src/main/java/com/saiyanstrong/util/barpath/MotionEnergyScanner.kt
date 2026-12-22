package com.saiyanstrong.util.barpath

import com.saiyanstrong.data.video.VideoFrameSource
import com.saiyanstrong.domain.util.MotionSample
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The quick, low-resolution pass behind the trim step's AUTO button: decodes the video at
 * [TARGET_WIDTH_PX] wide, keeps every [FRAME_STRIDE]-th frame, and measures the mean absolute
 * difference to the previous kept frame over the LOWER half of the picture (where the bar and the
 * plates move). Feeds [com.saiyanstrong.domain.util.AutoTrimDetector].
 */
class MotionEnergyScanner @Inject constructor(
    private val frameSource: VideoFrameSource,
) {
    suspend fun scan(
        videoPath: String,
        videoWidthPx: Int,
        videoHeightPx: Int,
        onProgress: ((Float) -> Unit)? = null,
        durationUs: Long = 0L,
    ): List<MotionSample> {
        // Upright frame WIDTH ≈ 320 px; the long side is scaled by the same factor.
        val longSide = max(videoWidthPx, videoHeightPx).coerceAtLeast(1)
        val scale = TARGET_WIDTH_PX / videoWidthPx.coerceAtLeast(1).toDouble()
        val maxLongSide = (longSide * min(scale, 1.0)).roundToInt().coerceAtLeast(1)

        val out = ArrayList<MotionSample>()
        val previous = Mat()
        val diff = Mat()
        try {
            frameSource.frames(videoPath, maxLongSide = maxLongSide).collect { frame ->
                if (frame.index % FRAME_STRIDE != 0) return@collect
                val half = Rect(0, frame.height / 2, frame.width, frame.height - frame.height / 2)
                val lower = frame.gray.submat(half)
                try {
                    if (!previous.empty() && previous.size() == lower.size()) {
                        Core.absdiff(lower, previous, diff)
                        out += MotionSample(frame.timestampUs, Core.mean(diff).`val`[0])
                    }
                    lower.copyTo(previous)
                } finally {
                    lower.release()
                }
                if (durationUs > 0) onProgress?.invoke((frame.timestampUs.toFloat() / durationUs).coerceIn(0f, 1f))
            }
        } finally {
            previous.release()
            diff.release()
        }
        return out
    }

    companion object {
        const val TARGET_WIDTH_PX = 320
        const val FRAME_STRIDE = 3
    }
}

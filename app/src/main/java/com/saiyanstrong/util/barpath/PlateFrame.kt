package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import com.saiyanstrong.data.video.VideoFrameSource
import javax.inject.Inject
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.opencv.android.Utils
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/**
 * One frame of the clip for [PlateFinder]: the edges of the whole picture ([widthPx] × [heightPx]) or of the square
 * around the plate, which is all the size check needs. [scale] = picture px per video px.
 */
class PlateFrame(val timestampMs: Long, val edges: EdgeMap, val widthPx: Int, val heightPx: Int, val scale: Double) {
    val shorterSide: Int get() = min(widthPx, heightPx)

    /** Only the part around ([x],[y]) (picture px) that the biggest plate can reach: a few MB less per frame. */
    fun around(x: Double, y: Double) = PlateFrame(timestampMs, edges.around(x, y, KEEP_REACH * shorterSide), widthPx, heightPx, scale)

    companion object {
        private const val KEEP_REACH = 0.44
    }
}

/** The picture's edges, lifted so that a dark clip gives the same strengths as a normally lit one. */
fun plateFrame(gray: Mat, timestampMs: Long, scale: Double): PlateFrame {
    val size = gray.cols() * gray.rows()
    val gx = FloatArray(size)
    val gy = FloatArray(size)
    readSlopes(gray, NORMAL_BLUR, gx, gy)
    var factor = lightFactor(gx, gy, gray.cols())
    if (factor > DARK_FACTOR) {
        // Dark or flat: smooth more first, or the noise is lifted with the edges.
        readSlopes(gray, DARK_BLUR, gx, gy)
        factor = lightFactor(gx, gy, gray.cols())
    }
    val lift = factor.coerceIn(1.0, MAX_LIFT).toFloat()
    if (lift != 1f) for (i in 0 until size) {
        gx[i] *= lift
        gy[i] *= lift
    }
    return PlateFrame(timestampMs, EdgeMap(gx, gy, gray.cols(), gray.rows()), gray.cols(), gray.rows(), scale)
}

fun plateFrame(picture: Bitmap, timestampMs: Long, videoWidthPx: Int): PlateFrame {
    check(OpenCvInitializer.ensureInitialized()) { "OpenCV native library failed to load" }
    val rgba = Mat()
    val gray = Mat()
    try {
        val bitmap = if (picture.config == Bitmap.Config.ARGB_8888) picture else picture.copy(Bitmap.Config.ARGB_8888, false)
        Utils.bitmapToMat(bitmap, rgba)
        Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
        return plateFrame(gray, timestampMs, picture.width.toDouble() / videoWidthPx)
    } finally {
        rgba.release()
        gray.release()
    }
}

/** What the edge strengths must be multiplied with to get a normally lit gym: their 80th percentile becomes 4. */
internal fun lightFactor(gx: FloatArray, gy: FloatArray, width: Int): Double {
    val columns = (width + LIGHT_STRIDE - 1) / LIGHT_STRIDE
    val rows = (gx.size / width + LIGHT_STRIDE - 1) / LIGHT_STRIDE
    val strengths = FloatArray(columns * rows) { k ->
        val i = (k / columns) * LIGHT_STRIDE * width + (k % columns) * LIGHT_STRIDE
        hypot(gx[i], gy[i])
    }
    strengths.sort()
    return NORMAL_STRENGTH / max(0.05, strengths[(0.8 * (strengths.size - 1)).toInt()].toDouble())
}

private fun readSlopes(gray: Mat, blur: Double, gx: FloatArray, gy: FloatArray) {
    val smooth = Mat()
    val slope = Mat()
    try {
        gray.convertTo(smooth, CvType.CV_32F)
        Imgproc.GaussianBlur(smooth, smooth, Size(0.0, 0.0), blur)
        Imgproc.Sobel(smooth, slope, CvType.CV_32F, 1, 0, 3, 0.125)
        slope.get(0, 0, gx)
        Imgproc.Sobel(smooth, slope, CvType.CV_32F, 0, 1, 3, 0.125)
        slope.get(0, 0, gy)
    } finally {
        smooth.release()
        slope.release()
    }
}

private const val NORMAL_BLUR = 1.5
private const val DARK_BLUR = 2.5
private const val NORMAL_STRENGTH = 4.0
private const val DARK_FACTOR = 1.6
private const val MAX_LIFT = 12.0
private const val LIGHT_STRIDE = 4

/** Reads frames for [PlateFinder] and for the pictures on the check screen. */
class PlateFrameReader @Inject constructor(
    private val frameSource: VideoFrameSource,
    private val videoFrames: VideoFrames,
) {
    /**
     * The frame the paused player shows at [atMs], read like the tracker reads it, so both work on the same one.
     * [fromMs] = the start of the trimmed part. Throws when the video can't be read.
     */
    suspend fun tapped(videoPath: String, atMs: Long, fromMs: Long): PlateFrame {
        val atUs = atMs * 1000
        var shown: Pair<Mat, Pair<Long, Double>>? = null
        try {
            frameSource.frames(videoPath, startUs = max(fromMs * 1000, atUs - LOOK_BACK_US), endUs = atUs).collect { frame ->
                shown?.first?.release()
                shown = frame.gray.clone() to (frame.timestampUs / 1000 to frame.scale)
            }
            shown?.let { (gray, at) -> return plateFrame(gray, at.first, at.second) }
        } finally {
            shown?.first?.release()
        }
        // Tapped before the first frame of the trimmed part: the tracker starts on that one.
        return frameSource.frames(videoPath, startUs = fromMs * 1000).map { plateFrame(it.gray, it.timestampUs / 1000, it.scale) }.first()
    }

    /** The frames at [timesMs] as pictures, passed on one by one; one that can't be read is left out. */
    fun <T> pictures(videoPath: String, timesMs: List<Long>, read: (atMs: Long, picture: Bitmap) -> T): List<T> =
        videoFrames.readFramesAt(videoPath, timesMs, VideoFrameSource.MAX_LONG_SIDE, read)

    private companion object {
        const val LOOK_BACK_US = 300_000L
    }
}

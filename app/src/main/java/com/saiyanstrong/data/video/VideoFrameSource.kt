package com.saiyanstrong.data.video

import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import com.saiyanstrong.util.barpath.OpenCvInitializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One decoded video frame, ready for analysis: 8-bit grayscale, upright, downscaled so its long
 * side is at most [VideoFrameSource.MAX_LONG_SIDE].
 *
 * [gray] is owned by [VideoFrameSource] and released as soon as the collector's block returns —
 * it is valid ONLY inside `collect { }`. Call `gray.clone()` to keep pixels beyond that, and do not
 * put `buffer()`/`conflate()` after the flow (the frame would be released before it's read).
 *
 * @param timestampUs the frame's real presentation timestamp from the container (never index/fps).
 * @param scale analysis px = upright source px × scale. Map a point back with `x / scale`.
 */
data class AnalysisFrame(
    val index: Int,
    val timestampUs: Long,
    val gray: Mat,
    val width: Int,
    val height: Int,
    val scale: Double,
)

/**
 * Sequential MediaCodec decode of a video file into a [Flow] of [AnalysisFrame]s. Only the luma
 * plane is read (no YUV→RGB). Decoding, resizing and rotation run on [Dispatchers.Default] in a
 * producer coroutine that stays [PIPELINE_DEPTH] frames ahead of the collector, so the next frame
 * decodes while the current one is being analysed. Cancelling the collector stops the decoder and
 * releases the codec and every Mat. Decode errors are thrown to the collector.
 */
class VideoFrameSource @Inject constructor() {

    /**
     * @param startUs/endUs optional presentation-time window (inclusive). Decoding seeks to the
     * sync frame before [startUs]; frames outside the window are decoded but not emitted. Indices
     * count emitted frames from 0.
     */
    fun frames(
        videoPath: String,
        maxLongSide: Int = MAX_LONG_SIDE,
        startUs: Long = 0L,
        endUs: Long = Long.MAX_VALUE,
    ): Flow<AnalysisFrame> = flow {
        coroutineScope {
            // Frames still queued when the collector stops are released here.
            val channel = Channel<AnalysisFrame>(PIPELINE_DEPTH) { it.gray.release() }
            launch(Dispatchers.Default) {
                val failure = runCatching { decode(videoPath, maxLongSide, startUs, endUs) { channel.send(it) } }
                channel.close(failure.exceptionOrNull())
            }
            channel.consumeEach { frame ->
                try {
                    emit(frame)
                } finally {
                    frame.gray.release()
                }
            }
        }
    }

    private suspend fun decode(
        videoPath: String,
        maxLongSide: Int,
        startUs: Long,
        endUs: Long,
        sink: suspend (AnalysisFrame) -> Unit,
    ) {
        check(OpenCvInitializer.ensureInitialized()) { "OpenCV native library failed to load" }
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val raw = Mat()
        val resized = Mat()
        try {
            extractor.setDataSource(videoPath)
            val track = selectVideoTrack(extractor)
                ?: throw IllegalArgumentException("No video track in $videoPath")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val rotation = readRotation(format, videoPath)
            if (startUs > 0) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            format.setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
            )
            val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            val info = MediaCodec.BufferInfo()
            var luma = ByteArray(0)
            var geometry: FrameGeometry? = null
            var inputDone = false
            var outputDone = false
            var index = 0
            var lastPtsUs = Long.MIN_VALUE

            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                if (!inputDone) inputDone = feedInput(decoder, extractor, endUs)

                val outIndex = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                if (outIndex < 0) continue  // try-again-later / format-changed
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                val ptsUs = info.presentationTimeUs
                if (ptsUs > endUs) outputDone = true  // output is in presentation order
                // Real PTS only; a duplicate or backwards timestamp is dropped, never re-derived.
                val wanted = info.size > 0 && ptsUs > lastPtsUs && ptsUs in startUs..endUs
                val image = if (wanted) decoder.getOutputImage(outIndex) else null
                if (image == null) {
                    decoder.releaseOutputBuffer(outIndex, false)
                    continue
                }
                val crop = image.cropRect
                val w = crop.width()
                val h = crop.height()
                if (luma.size != w * h) luma = ByteArray(w * h)
                copyLuma(image, crop.left, crop.top, w, h, luma)
                image.close()
                decoder.releaseOutputBuffer(outIndex, false)

                val geo = geometry?.takeIf { it.codedWidth == w && it.codedHeight == h }
                    ?: frameGeometry(w, h, rotation, maxLongSide).also { geometry = it }
                if (raw.cols() != w || raw.rows() != h) raw.create(h, w, CvType.CV_8UC1)
                raw.put(0, 0, luma)
                val gray = Mat()
                try {
                    toUpright(raw, resized, gray, geo)
                } catch (t: Throwable) {
                    gray.release()
                    throw t
                }
                lastPtsUs = ptsUs
                // If sink fails (collector gone), the channel's onUndeliveredElement releases gray.
                sink(AnalysisFrame(index++, ptsUs, gray, geo.outWidth, geo.outHeight, geo.scale))
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
            raw.release()
            resized.release()
        }
    }

    /**
     * Queues one compressed sample (or EOS). Returns true once end of stream has been queued.
     * Input stops a little past [endUs] — B-frames decode out of order, so later samples can still
     * be needed for frames inside the window.
     */
    private fun feedInput(decoder: MediaCodec, extractor: MediaExtractor, endUs: Long): Boolean {
        val inIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
        if (inIndex < 0) return false
        val buffer = decoder.getInputBuffer(inIndex) ?: return false
        val size = extractor.readSampleData(buffer, 0)
        val pastWindow = endUs != Long.MAX_VALUE && extractor.sampleTime > endUs + INPUT_MARGIN_US
        if (size < 0 || pastWindow) {
            decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            return true
        }
        decoder.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
        extractor.advance()
        return false
    }

    /** Downscale first (fewer pixels to rotate), then rotate to display orientation into [out]. */
    private fun toUpright(raw: Mat, resized: Mat, out: Mat, geo: FrameGeometry) {
        val src = if (geo.scale < 1.0) {
            Imgproc.resize(
                raw, resized,
                Size(geo.resizeWidth.toDouble(), geo.resizeHeight.toDouble()),
                0.0, 0.0, Imgproc.INTER_AREA,
            )
            resized
        } else {
            raw
        }
        when (geo.rotation) {
            90 -> Core.rotate(src, out, Core.ROTATE_90_CLOCKWISE)
            180 -> Core.rotate(src, out, Core.ROTATE_180)
            270 -> Core.rotate(src, out, Core.ROTATE_90_COUNTERCLOCKWISE)
            else -> src.copyTo(out)
        }
    }

    /** Copies the visible part of the Y plane, honouring its row/pixel strides. */
    private fun copyLuma(image: Image, left: Int, top: Int, width: Int, height: Int, out: ByteArray) {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        for (row in 0 until height) {
            val base = (top + row) * rowStride + left * pixelStride
            val outBase = row * width
            if (pixelStride == 1) {
                buffer.position(base)
                buffer.get(out, outBase, width)
            } else {
                for (col in 0 until width) out[outBase + col] = buffer.get(base + col * pixelStride)
            }
        }
    }

    private fun selectVideoTrack(extractor: MediaExtractor): Int? =
        (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
        }

    /** Clockwise rotation needed to display upright: container format first, retriever fallback. */
    private fun readRotation(format: MediaFormat, videoPath: String): Int {
        if (format.containsKey(MediaFormat.KEY_ROTATION)) return format.getInteger(MediaFormat.KEY_ROTATION)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (t: Exception) {
            0
        } finally {
            retriever.release()
        }
    }

    companion object {
        const val MAX_LONG_SIDE = 1280
        private const val PIPELINE_DEPTH = 2
        private const val TIMEOUT_US = 10_000L
        private const val INPUT_MARGIN_US = 500_000L
    }
}

/**
 * Pure size/rotation math for one decoded frame. [codedWidth]×[codedHeight] is the visible decoded
 * size in stored orientation; [displayWidth]×[displayHeight] is upright. The frame is resized to
 * [resizeWidth]×[resizeHeight] (still stored orientation), then rotated to [outWidth]×[outHeight].
 */
internal data class FrameGeometry(
    val codedWidth: Int,
    val codedHeight: Int,
    val rotation: Int,
    val displayWidth: Int,
    val displayHeight: Int,
    val outWidth: Int,
    val outHeight: Int,
    val resizeWidth: Int,
    val resizeHeight: Int,
    val scale: Double,
)

/** Never upscales: a video already within [maxLongSide] keeps its size (scale 1). */
internal fun frameGeometry(codedWidth: Int, codedHeight: Int, rotationDegrees: Int, maxLongSide: Int): FrameGeometry {
    val rotation = normalizeRotation(rotationDegrees)
    val quarterTurn = rotation == 90 || rotation == 270
    val displayWidth = if (quarterTurn) codedHeight else codedWidth
    val displayHeight = if (quarterTurn) codedWidth else codedHeight
    val scale = min(1.0, maxLongSide.toDouble() / max(displayWidth, displayHeight))
    val outWidth = max(1, (displayWidth * scale).roundToInt())
    val outHeight = max(1, (displayHeight * scale).roundToInt())
    return FrameGeometry(
        codedWidth = codedWidth,
        codedHeight = codedHeight,
        rotation = rotation,
        displayWidth = displayWidth,
        displayHeight = displayHeight,
        outWidth = outWidth,
        outHeight = outHeight,
        resizeWidth = if (quarterTurn) outHeight else outWidth,
        resizeHeight = if (quarterTurn) outWidth else outHeight,
        scale = scale,
    )
}

/** Maps any multiple of 90 (incl. negative) into 0/90/180/270; anything else is treated as 0. */
internal fun normalizeRotation(degrees: Int): Int {
    val r = ((degrees % 360) + 360) % 360
    return if (r % 90 == 0) r else 0
}

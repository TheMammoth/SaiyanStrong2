package com.zudon.app.util.barpath

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.Build
import android.util.Log
import com.zudon.app.domain.model.ArmRuler
import com.zudon.app.domain.model.BarPathSample
import com.zudon.app.domain.model.CameraModel
import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.domain.util.PhoneTilt
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The files a saved video analysis keeps on the phone, in `filesDir/analyses/`: the trimmed clip,
 * a small thumbnail and the tracked bar path (JSON). Files no analysis points at any more are
 * removed by [deleteUnreferenced].
 */
@Singleton
class AnalysisMediaStore @Inject constructor(@ApplicationContext private val context: Context) {

    private val dir: File get() = File(context.filesDir, DIR).apply { mkdirs() }

    /** The saved clip and the original-video time (µs) of its t = 0. */
    data class SavedClip(val path: String, val startUs: Long)

    /**
     * Copies the video track between [startUs] and [endUs] into a new MP4 (no re-encode). The copy
     * starts at the keyframe at or before [startUs], so it can begin up to ~1 s earlier than asked;
     * its timestamps start at 0, and [SavedClip.startUs] says where that is in the original video.
     */
    fun saveClip(sourcePath: String, startUs: Long, endUs: Long, outFile: File? = null): SavedClip? {
        val out = outFile ?: File(dir, "${UUID.randomUUID()}.mp4")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            extractor.setDataSource(sourcePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return null
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer.setOrientationHint(rotationOf(sourcePath))
            val outTrack = muxer.addTrack(format)
            muxer.start()

            extractor.seekTo(startUs.coerceAtLeast(0L), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val bufferSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(1 shl 20)
            } else 8 shl 20
            val buffer = ByteBuffer.allocate(bufferSize)
            val info = MediaCodec.BufferInfo()
            var firstUs = -1L
            while (true) {
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val sampleUs = extractor.sampleTime
                if (firstUs < 0) firstUs = sampleUs
                if (sampleUs > endUs + END_SLACK_US) break
                // Frames shown before the first keyframe can't be decoded without what came before it.
                if (sampleUs >= firstUs) {
                    info.set(0, size, sampleUs - firstUs, extractor.sampleFlags.toCodecFlags())
                    muxer.writeSampleData(outTrack, buffer, info)
                }
                extractor.advance()
            }
            muxer.stop()
            if (firstUs < 0) null else SavedClip(out.absolutePath, firstUs)
        } catch (t: Throwable) {
            Log.w(TAG, "saving the clip failed", t)
            out.delete()
            null
        } finally {
            runCatching { muxer?.release() }
            extractor.release()
        }
    }

    /** The end of a video is written last: when that's readable, all of it is there. */
    fun isWhole(path: String): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) > 0
        } catch (t: Throwable) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** A small JPEG of the frame at [atUs] (source video time). */
    fun saveThumbnail(sourcePath: String, atUs: Long): String? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(sourcePath)
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMB_PX, THUMB_PX)
            } else {
                retriever.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { full ->
                    val scale = THUMB_PX.toFloat() / maxOf(full.width, full.height)
                    Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true)
                }
            } ?: return null
            val out = File(dir, "${UUID.randomUUID()}.jpg")
            out.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            out.absolutePath
        } catch (t: Throwable) {
            Log.w(TAG, "saving the thumbnail failed", t)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun saveTrack(samples: List<BarPathSample>): String? = runCatching {
        val out = File(dir, "${UUID.randomUUID()}.json")
        out.writeText(trackToText(samples))
        out.absolutePath
    }.onFailure { Log.w(TAG, "saving the track failed", it) }.getOrNull()

    fun loadTrack(path: String): List<BarPathSample>? = runCatching {
        trackFromText(File(path).readText())
    }.onFailure { Log.w(TAG, "reading the track failed", it) }.getOrNull()

    fun isThere(path: String): Boolean = File(path).isFile

    fun delete(vararg paths: String?) {
        paths.filterNotNull().forEach { File(it).delete() }
    }

    /** Deletes every file in the analyses folder that isn't in [referenced]. */
    fun deleteUnreferenced(referenced: Set<String>) {
        dir.listFiles()?.forEach { file -> if (file.absolutePath !in referenced) file.delete() }
    }

    private fun rotationOf(path: String): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (t: Throwable) {
            0
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun Int.toCodecFlags(): Int {
        var flags = 0
        if (this and MediaExtractor.SAMPLE_FLAG_SYNC != 0) flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        return flags
    }

    private companion object {
        const val TAG = "AnalysisMediaStore"
        const val DIR = "analyses"
        const val THUMB_PX = 320
        /** Keep frames a little past the trim end (B-frames arrive out of order). */
        const val END_SLACK_US = 300_000L
    }
}

private val json = Json { ignoreUnknownKeys = true }

internal fun trackToText(samples: List<BarPathSample>): String {
    val first = samples.firstOrNull()
    val file = TrackFile(
        samples.map { it.toDto() },
        tilt = first?.plateTilt?.let { TiltDto(it.angleDeg, it.verticalFactor) },
        lean = first?.phoneLean?.let { LeanDto(it.upDownDeg, it.sidewaysDeg) },
        unsure = first?.plateUnsure == true,
        arm = first?.ruler?.let { ArmDto(it.armCm, it.powerKg) }
    )
    return json.encodeToString(TrackFile.serializer(), file)
}

internal fun trackFromText(text: String): List<BarPathSample> {
    val file = json.decodeFromString(TrackFile.serializer(), text)
    val tilt = file.tilt?.let { PlateTilt(it.angle, it.vertical) }
    val lean = file.lean?.let { PhoneTilt(it.upDown, it.sideways) }
    val ruler = file.arm?.let { ArmRuler(it.cm, it.kg) }
    return file.samples.map { it.toSample().copy(plateTilt = tilt, phoneLean = lean, plateUnsure = file.unsure, ruler = ruler) }
}

/** [unsure] = the app wasn't sure about the plate; missing in tracks saved before v0.123.0. */
@Serializable
private class TrackFile(
    val samples: List<TrackSampleDto>, val tilt: TiltDto? = null, val lean: LeanDto? = null, val unsure: Boolean = false,
    val arm: ArmDto? = null,
)

/** [ArmRuler] of the whole track; only pull-ups, chin-ups and dips filmed from v0.167.0 on have it. */
@Serializable
private class ArmDto(val cm: Double, val kg: Double)

/** [PhoneTilt] of the whole track; only in-app recordings from v0.109.0 on have it. */
@Serializable
private class LeanDto(val upDown: Double, val sideways: Double)

/** [PlateTilt] of the whole track; missing in tracks saved before v0.105.0. */
@Serializable
private class TiltDto(val angle: Double, val vertical: Double)

/** One tracked frame. Short names keep the file small (hundreds of frames). */
@Serializable
private class TrackSampleDto(
    val t: Long,
    val x: Double,
    val y: Double,
    val sx: Double? = null,
    val sy: Double? = null,
    val d: Double? = null,
    val lost: Boolean = false,
    val low: Boolean = false,
    val h: List<Double>? = null,
    val c: Double? = null,
    val n: Int? = null,
    val ok: Boolean? = null,
    val m: CameraModel? = null,
    val q: Int? = null,
    val e: Double? = null,
    val edge: Boolean = false,
    val ox: Double? = null,
    val oy: Double? = null,
    val us: Long? = null,
    val tn: Int? = null,
)

private fun BarPathSample.toDto() = TrackSampleDto(
    t = timestampMs, x = xPx, y = yPx, sx = stableXPx, sy = stableYPx, d = apparentDiameterPx,
    lost = interpolated, low = lowStability, h = homography?.toList(), c = confidence, n = inliers,
    ok = homographyAccepted, m = cameraModel, q = inlierQuarters,
    e = edgeScore, edge = byEdge, ox = otherXPx, oy = otherYPx, us = timestampUs, tn = templateNumber
)

private fun TrackSampleDto.toSample() = BarPathSample(
    timestampMs = t, xPx = x, yPx = y, apparentDiameterPx = d, stableXPx = sx, stableYPx = sy,
    interpolated = lost, lowStability = low, homography = h?.toDoubleArray(), confidence = c, inliers = n,
    homographyAccepted = ok, cameraModel = m, inlierQuarters = q,
    edgeScore = e, byEdge = edge, otherXPx = ox, otherYPx = oy, timestampUs = us, templateNumber = tn
)

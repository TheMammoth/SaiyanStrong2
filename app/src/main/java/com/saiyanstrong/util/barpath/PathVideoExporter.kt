package com.saiyanstrong.util.barpath

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Draws over one frame of the exported video: canvas, its width and height, and the time since the cut (µs). */
typealias FramePainter = (canvas: Canvas, width: Int, height: Int, exportedUs: Long) -> Unit

/**
 * Makes an MP4 (H.264, no sound, normal colours also from an HDR clip) of a part of a video with something
 * drawn on every frame. The file is in cache/shares/ and replaces the one made before.
 */
@Singleton
@OptIn(UnstableApi::class)
class PathVideoExporter @Inject constructor(@ApplicationContext private val context: Context) {

    /**
     * [startMs] and [endMs] (null = to the end) are the file's own time. [sizeFor] gets the upright picture size
     * and gives the exported one. Throws when it fails; cancelling removes the unfinished file.
     */
    suspend fun export(
        sourcePath: String, startMs: Long, endMs: Long?, sizeFor: (Int, Int) -> Pair<Int, Int>,
        paint: FramePainter, onProgress: (percent: Int) -> Unit,
    ): File {
        val source = withContext(Dispatchers.IO) {
            clearExports(context)
            readSource(sourcePath)
        }
        val (width, height) = sizeFor(source.width, source.height)
        val out = File(sharesDir(context).apply { mkdirs() }, "$PREFIX${System.currentTimeMillis()}.mp4")
        val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs)
            // An end past the file's own end is refused.
            .apply { if (endMs != null && endMs < source.durationMs) setEndPositionMs(endMs) }.build()
        val item = MediaItem.Builder().setUri(Uri.fromFile(File(sourcePath))).setClippingConfiguration(clipping).build()
        val effects = Effects(
            ImmutableList.of(),
            listOf<Effect>(
                Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_STRETCH_TO_FIT),
                OverlayEffect(ImmutableList.of(FrameOverlay(paint)))
            )
        )
        val edited = EditedMediaItem.Builder(item).setRemoveAudio(true).setEffects(effects).build()
        val composition = Composition.Builder(EditedMediaItemSequence(edited))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build()
        try {
            // Transformer wants every call on one thread with a looper.
            withContext(Dispatchers.Main) { run(composition, out, onProgress) }
        } catch (t: Throwable) {
            out.delete()
            throw t
        }
        return out
    }

    private suspend fun run(composition: Composition, out: File, onProgress: (Int) -> Unit) = coroutineScope {
        val transformer = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).build()
        val progress = launch {
            val holder = ProgressHolder()
            while (true) {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                delay(PROGRESS_EVERY_MS)
            }
        }
        var finished = false
        try {
            suspendCancellableCoroutine { continuation ->
                transformer.addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finished = true
                        if (continuation.isActive) continuation.resume(Unit)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        finished = true
                        if (continuation.isActive) continuation.resumeWithException(exportException)
                    }
                })
                transformer.start(composition, out.absolutePath)
            }
        } finally {
            progress.cancel()
            if (!finished) transformer.cancel()
        }
    }

    private class Source(val width: Int, val height: Int, val durationMs: Long)

    /** The picture as it's shown: phones store portrait clips sideways with a rotation flag. */
    private fun readSource(path: String): Source {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull()
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: error("No video size")
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: error("No video size")
            val sideways = (number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) ?: 0L) % 180 != 0L
            val durationMs = number(MediaMetadataRetriever.METADATA_KEY_DURATION) ?: 0L
            return if (sideways) Source(height, width, durationMs) else Source(width, height, durationMs)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** One bitmap for the whole video: wiped and drawn on again for each frame. */
    private class FrameOverlay(private val paint: FramePainter) : BitmapOverlay() {
        private var bitmap: Bitmap? = null
        private var canvas: Canvas? = null

        override fun configure(videoSize: Size) {
            super.configure(videoSize)
            val current = bitmap
            if (current != null && current.width == videoSize.width && current.height == videoSize.height) return
            val new = Bitmap.createBitmap(videoSize.width, videoSize.height, Bitmap.Config.ARGB_8888)
            bitmap = new
            canvas = Canvas(new)
        }

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            val frame = checkNotNull(bitmap)
            frame.eraseColor(Color.TRANSPARENT)
            paint(checkNotNull(canvas), frame.width, frame.height, presentationTimeUs)
            return frame
        }
    }

    companion object {
        private const val PREFIX = "saiyanstrong-video-"
        private const val PROGRESS_EVERY_MS = 250L

        private fun sharesDir(context: Context) = File(context.cacheDir, "shares")

        /** Android doesn't say when sharing is done, so the old video goes before a new one and at app start. */
        fun clearExports(context: Context) {
            sharesDir(context).listFiles { file -> file.name.startsWith(PREFIX) }?.forEach { it.delete() }
        }
    }
}

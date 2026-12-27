package com.zudon.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Draws over one frame of the exported video: canvas, its width and height, and the time since the cut (µs). */
typealias FramePainter = (canvas: Canvas, width: Int, height: Int, exportedUs: Long) -> Unit

/** Makes a video file with something drawn on every frame: a lift with its path, or the opening of a recap. */
@OptIn(UnstableApi::class)
class OverlayVideoMaker @Inject constructor() {

    /** Writes [composition] into [out]. Throws when it fails. Failed or cancelled, the unfinished file is removed. */
    suspend fun make(composition: Composition, transformer: Transformer.Builder, out: File, onProgress: (percent: Int) -> Unit): File {
        try {
            // Transformer wants every call on one thread with a looper.
            withContext(Dispatchers.Main) { run(composition, transformer.build(), out, onProgress) }
        } catch (t: Throwable) {
            out.delete()
            throw t
        }
        return out
    }

    private suspend fun run(composition: Composition, transformer: Transformer, out: File, onProgress: (Int) -> Unit) = coroutineScope {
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

    /** One bitmap for the whole video: wiped and drawn on again for each frame. */
    private class FrameOverlay(private val paint: FramePainter) : BitmapOverlay() {
        private var bitmap: Bitmap? = null
        private var canvas: Canvas? = null

        override fun configure(videoSize: Size) {
            super.configure(videoSize)
            val current = bitmap
            if (current != null && current.width == videoSize.width && current.height == videoSize.height) return
            val new = orFail { Bitmap.createBitmap(videoSize.width, videoSize.height, Bitmap.Config.ARGB_8888) }
            bitmap = new
            canvas = Canvas(new)
        }

        override fun getBitmap(presentationTimeUs: Long): Bitmap {
            val frame = checkNotNull(bitmap)
            frame.eraseColor(Color.TRANSPARENT)
            orFail { paint(checkNotNull(canvas), frame.width, frame.height, presentationTimeUs) }
            return frame
        }

        /** media3 only sees exceptions. After an error it would wait for a frame that never comes. */
        private inline fun <T> orFail(work: () -> T): T = try {
            work()
        } catch (e: OutOfMemoryError) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val PROGRESS_EVERY_MS = 250L

        /** The source stretched to [width] × [height], with [paint] on every frame. */
        fun painted(width: Int, height: Int, paint: FramePainter) = Effects(
            ImmutableList.of(),
            listOf<Effect>(
                Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_STRETCH_TO_FIT),
                OverlayEffect(ImmutableList.of(FrameOverlay(paint)))
            )
        )

        private fun sharesDir(context: Context) = File(context.cacheDir, "shares")

        fun newFile(context: Context, prefix: String) = File(sharesDir(context).apply { mkdirs() }, "$prefix${System.currentTimeMillis()}.mp4")

        /** Removes everything in cache/shares/ that starts with [prefix]. */
        fun clear(context: Context, prefix: String) {
            sharesDir(context).listFiles { file -> file.name.startsWith(prefix) }?.forEach { it.delete() }
        }
    }
}

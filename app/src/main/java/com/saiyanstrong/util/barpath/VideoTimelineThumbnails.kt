package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import javax.inject.Inject
import kotlin.math.roundToInt

/** Small frames for the trim step's timeline strip, one every [INTERVAL_MS], delivered one by one. */
class VideoTimelineThumbnails @Inject constructor() {

    /** Video length in ms from the container (0 when unknown). */
    fun durationMs(videoPath: String): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoPath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)

    /**
     * Extracts one frame every [INTERVAL_MS] (at most [MAX_THUMBNAILS], spread evenly) at
     * [heightPx] tall, calling [onThumbnail] with (slot index, total slots, bitmap) as each arrives.
     */
    suspend fun extract(
        videoPath: String,
        durationMs: Long,
        heightPx: Int = THUMB_HEIGHT_PX,
        onThumbnail: (index: Int, count: Int, bitmap: Bitmap) -> Unit,
    ) {
        if (durationMs <= 0) return
        val count = (durationMs / INTERVAL_MS).toInt().coerceIn(1, MAX_THUMBNAILS)
        val stepMs = durationMs.toDouble() / count
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoPath)
            for (i in 0 until count) {
                currentCoroutineContext().ensureActive()
                val atUs = ((i + 0.5) * stepMs * 1000).toLong()
                val frame = runCatching { frameAt(retriever, atUs, heightPx) }.getOrNull() ?: continue
                onThumbnail(i, count, frame)
            }
        } finally {
            retriever.release()
        }
    }

    private fun frameAt(retriever: MediaMetadataRetriever, atUs: Long, heightPx: Int): Bitmap? {
        val option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            // Aspect is kept; a large width bound lets the height decide.
            return retriever.getScaledFrameAtTime(atUs, option, heightPx * 4, heightPx)
        }
        val full = retriever.getFrameAtTime(atUs, option) ?: return null
        val width = (full.width * heightPx / full.height.toDouble()).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(full, width, heightPx, true).also { if (it !== full) full.recycle() }
    }

    companion object {
        const val INTERVAL_MS = 500L
        const val MAX_THUMBNAILS = 60
        const val THUMB_HEIGHT_PX = 96
    }
}

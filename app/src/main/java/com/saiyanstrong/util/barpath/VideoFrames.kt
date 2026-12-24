package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import javax.inject.Inject
import kotlin.math.roundToInt

/** Reads a video's display size and single still frames. */
class VideoFrames @Inject constructor() {

    /** The video's DISPLAY dimensions (width, height) — rotation-applied, so they match both the
     * coordinate space of the tracked centroids (getFrameAtTime returns rotation-applied frames)
     * and what a player renders. Needed to map centroids onto the replay video. (0,0) if unknown. */
    fun videoDimensions(videoPath: String): Pair<Int, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) h to w else w to h
        } finally {
            retriever.release()
        }
    }

    /**
     * The frames nearest [timesMs], at most [maxSide] px on the long side, passed to [read] one by one.
     * One that can't be read is left out.
     */
    fun <T> readFramesAt(videoPath: String, timesMs: List<Long>, maxSide: Int, read: (atMs: Long, picture: Bitmap) -> T): List<T> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            timesMs.mapNotNull { ms -> retriever.frameUpTo(ms, maxSide)?.let { read(ms, it) } }
        } finally {
            retriever.release()
        }
    }

    private fun MediaMetadataRetriever.frameUpTo(ms: Long, maxSide: Int): Bitmap? {
        fun side(key: Int) = extractMetadata(key)?.toIntOrNull() ?: 0
        val longSide = maxOf(side(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH), side(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
        if (longSide > maxSide && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            return getScaledFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST, maxSide, maxSide)
        }
        val full = getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST) ?: return null
        val scale = maxSide.toDouble() / maxOf(full.width, full.height)
        return if (scale >= 1.0) full
        else Bitmap.createScaledBitmap(full, (full.width * scale).roundToInt(), (full.height * scale).roundToInt(), true)
    }
}

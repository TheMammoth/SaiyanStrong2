package com.saiyanstrong.util.barpath

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import javax.inject.Inject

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

    /** The frame nearest [ms] — the still for the plate-tap confirm step. Rotation-applied. */
    fun extractFrameAt(videoPath: String, ms: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            retriever.getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
        } finally {
            retriever.release()
        }
    }
}

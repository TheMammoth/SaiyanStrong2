package com.zudon.app.util.barpath

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Transformer
import com.zudon.app.util.FramePainter
import com.zudon.app.util.OverlayVideoMaker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Makes an MP4 (H.264, no sound, normal colours also from an HDR clip) of a part of a video with something
 * drawn on every frame. The file is in cache/shares/ and replaces the one made before.
 */
@Singleton
@OptIn(UnstableApi::class)
class PathVideoExporter @Inject constructor(@ApplicationContext private val context: Context, private val videoMaker: OverlayVideoMaker) {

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
        val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs)
            // An end past the file's own end is refused.
            .apply { if (endMs != null && endMs < source.durationMs) setEndPositionMs(endMs) }.build()
        val item = MediaItem.Builder().setUri(Uri.fromFile(File(sourcePath))).setClippingConfiguration(clipping).build()
        val edited = EditedMediaItem.Builder(item).setRemoveAudio(true).setEffects(OverlayVideoMaker.painted(width, height, paint)).build()
        val composition = Composition.Builder(EditedMediaItemSequence(edited))
            .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build()
        val transformer = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264)
        return videoMaker.make(composition, transformer, OverlayVideoMaker.newFile(context, PREFIX), onProgress)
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

    companion object {
        private const val PREFIX = "zudon-video-"

        /** Android doesn't say when sharing is done, so the old video goes before a new one and at app start. */
        fun clearExports(context: Context) = OverlayVideoMaker.clear(context, PREFIX)
    }
}

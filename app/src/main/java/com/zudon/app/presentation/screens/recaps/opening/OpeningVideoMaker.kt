package com.zudon.app.presentation.screens.recaps.opening

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.zudon.app.R
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.OpeningTimes
import com.zudon.app.domain.repository.ExerciseDrawingRepository
import com.zudon.app.domain.util.OpeningVideo
import com.zudon.app.presentation.components.ExerciseArtBook
import com.zudon.app.presentation.theme.MangaDay
import com.zudon.app.util.OpeningSound
import com.zudon.app.util.OverlayVideoMaker
import com.zudon.app.util.toWavFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The opening of a recap as an MP4 with sound, always upright and in the day edition. The file is in cache/shares/ and replaces the one
 * made before. Nothing is kept here: the pictures go with the call.
 */
@OptIn(UnstableApi::class)
class OpeningVideoMaker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val videoMaker: OverlayVideoMaker,
    private val openingSound: OpeningSound,
    private val drawingRepository: ExerciseDrawingRepository,
) {
    /** [card] = the share picture of the recap, at the end. Throws when it fails; cancelling removes the unfinished file. */
    suspend fun make(plan: OpeningPlan, card: Bitmap, onProgress: (percent: Int) -> Unit): File {
        withContext(Dispatchers.IO) { clearExports(context) }
        val out = OverlayVideoMaker.newFile(context, PREFIX)
        val sound = File(out.path + ".wav")
        val blank = File(out.path + ".png")
        try {
            val painter = OpeningVideoPainter(painterOf(plan), plan.times, card)
            withContext(Dispatchers.IO) {
                val mix = openingSound.forVideo(plan)
                sound.writeBytes(mix.toWavFile(OpeningVideo.samples(plan.times, mix.sampleRate)))
                writeBlank(blank)
            }
            return videoMaker.make(composition(plan.times, blank, sound, painter, onProgress), transformer(), out) {
                // For a picture as the source it says 100% at once: the frames drawn so far are counted instead.
            }
        } finally {
            sound.delete()
            blank.delete()
        }
    }

    private suspend fun painterOf(plan: OpeningPlan): OpeningPainter {
        val drawings = checkNotNull(drawingRepository.get()) { "No drawings" }
        val typeface = checkNotNull(ResourcesCompat.getFont(context, R.font.dela_gothic_one)) { "No font" }
        return OpeningPainter.prepare(plan, OpeningLayout(OpeningVideo.WIDTH_PX, OpeningVideo.HEIGHT_PX), MangaDay, typeface, ExerciseArtBook(drawings))
    }

    /** A video needs a source: a small empty picture, and every frame is painted over it. */
    private fun writeBlank(file: File) {
        val bitmap = Bitmap.createBitmap(OpeningVideo.WIDTH_PX / 10, OpeningVideo.HEIGHT_PX / 10, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun composition(times: OpeningTimes, blank: File, sound: File, painter: OpeningVideoPainter, onProgress: (Int) -> Unit): Composition {
        val durationUs = OpeningVideo.durationUs(times)
        val effects = OverlayVideoMaker.painted(OpeningVideo.WIDTH_PX, OpeningVideo.HEIGHT_PX) { canvas, _, _, exportedUs ->
            painter.draw(canvas, exportedUs / 1_000_000f)
            onProgress((exportedUs * 100 / durationUs).toInt())
        }
        val picture = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(blank)))
            .setDurationUs(durationUs).setFrameRate(OpeningVideo.FRAMES_PER_SECOND).setEffects(effects).build()
        val audio = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(sound))).setRemoveVideo(true).build()
        return Composition.Builder(EditedMediaItemSequence(picture), EditedMediaItemSequence(audio)).build()
    }

    private fun transformer() = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
        .setEncoderFactory(
            DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(OpeningVideo.BITS_PER_SECOND).build()).build()
        )

    companion object {
        /** Not that of the lift videos: making one of those must not take this one away. */
        private const val PREFIX = "zudon-recap-video-"

        /** The video, and what was left of one that was never finished. Before a new one and at app start. */
        fun clearExports(context: Context) = OverlayVideoMaker.clear(context, PREFIX)
    }
}

/** Every frame of the video: the opening, then the share picture in the middle of its paper. */
private class OpeningVideoPainter(private val opening: OpeningPainter, private val times: OpeningTimes, private val card: Bitmap) {
    fun draw(canvas: Canvas, seconds: Float) {
        val share = OpeningVideo.lastPictureShare(times, seconds)
        if (share < 1f) opening.draw(canvas, minOf(seconds, times.end))
        if (share <= 0f) return
        val saved = if (share < 1f) canvas.saveLayerAlpha(null, (share * 255).toInt()) else canvas.save()
        opening.drawPaper(canvas)
        canvas.drawBitmap(card, (canvas.width - card.width) / 2f, (canvas.height - card.height) / 2f, null)
        canvas.restoreToCount(saved)
    }
}

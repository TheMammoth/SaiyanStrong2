package com.zudon.app.presentation.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.LruCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asImageBitmap
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.roundToInt

/** Only the first levels follow the edition; [isNight] is false for all others. */
private data class LevelPictureKey(
    val stage: ZudonStage, val isNight: Boolean, val widthPx: Int, val heightPx: Int, val density: Float, val roomPx: Float
)

/** The finished pictures, each drawn once per size: scrolling only copies them. */
private object LevelPictures {
    private const val MAX_BYTES = 32 * 1024 * 1024

    private val pictures = object : LruCache<LevelPictureKey, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: LevelPictureKey, value: Bitmap) = value.allocationByteCount
    }

    fun of(key: LevelPictureKey, colors: MangaColors): Bitmap = pictures.get(key) ?: draw(key, colors).also { pictures.put(key, it) }

    private fun draw(key: LevelPictureKey, colors: MangaColors): Bitmap {
        val bitmap = Bitmap.createBitmap(key.widthPx, key.heightPx, Bitmap.Config.ARGB_8888)
        drawLevel(Canvas(bitmap), key.widthPx.toFloat(), key.heightPx.toFloat(), key.density, key.stage, colors, key.roomPx)
        bitmap.prepareToDraw()
        return bitmap
    }
}

/**
 * The lifter with the body of [stage]: only for the level of the user, never for an exercise (that is [Hero] or
 * [ExercisePicture]). [isFramed] = the picture reaches the edge of a `cutBox(clip = true)`: he keeps [FrameRoom] from it, or the
 * frame covers the plates and the feet. Decoration: no content description. No graphics layer, so it also comes out in a share card.
 */
@Composable
fun LevelHero(stage: ZudonStage, modifier: Modifier = Modifier, isFramed: Boolean = false) {
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val widthPx = size.width.roundToInt()
        val heightPx = size.height.roundToInt()
        val isNight = colors.isNight && stage <= ZudonStage.ENHANCED_HUMAN
        val roomPx = if (isFramed) minOf(FrameRoom.toPx(), size.minDimension / 6) else 0f
        val picture = if (widthPx <= 0 || heightPx <= 0) null else {
            LevelPictures.of(LevelPictureKey(stage, isNight, widthPx, heightPx, density, roomPx), colors).asImageBitmap()
        }
        onDrawBehind { picture?.let { drawImage(it) } }
    })
}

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
private data class LevelPictureKey(val stage: ZudonStage, val isComing: Boolean, val isNight: Boolean, val widthPx: Int, val heightPx: Int, val density: Float)

/** The finished pictures, each drawn once per size: scrolling only copies them. */
private object LevelPictures {
    private const val MAX_BYTES = 32 * 1024 * 1024

    private val pictures = object : LruCache<LevelPictureKey, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: LevelPictureKey, value: Bitmap) = value.allocationByteCount
    }

    fun of(key: LevelPictureKey, colors: MangaColors): Bitmap = pictures.get(key) ?: draw(key, colors).also { pictures.put(key, it) }

    private fun draw(key: LevelPictureKey, colors: MangaColors): Bitmap {
        val bitmap = Bitmap.createBitmap(key.widthPx, key.heightPx, Bitmap.Config.ARGB_8888)
        val width = key.widthPx.toFloat()
        val height = key.heightPx.toFloat()
        if (key.isComing) drawComingLevel(Canvas(bitmap), width, height, key.stage)
        else drawLevel(Canvas(bitmap), width, height, key.density, key.stage, colors)
        bitmap.prepareToDraw()
        return bitmap
    }
}

/**
 * The lifter with the body of [stage]: only for the level of the user, never for an exercise (that is [Hero] or
 * [ExercisePicture]). [isComing] = not reached yet, a dark outline. Decoration: no content description. No graphics layer, so
 * it also comes out in a share card.
 */
@Composable
fun LevelHero(stage: ZudonStage, modifier: Modifier = Modifier, isComing: Boolean = false) {
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val widthPx = size.width.roundToInt()
        val heightPx = size.height.roundToInt()
        val followsEdition = !isComing && stage <= ZudonStage.ENHANCED_HUMAN
        val picture = if (widthPx <= 0 || heightPx <= 0) null else {
            LevelPictures.of(LevelPictureKey(stage, isComing, colors.isNight && followsEdition, widthPx, heightPx, density), colors).asImageBitmap()
        }
        onDrawBehind { picture?.let { drawImage(it) } }
    })
}

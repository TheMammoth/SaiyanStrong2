package com.zudon.app.presentation.components

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.zudon.app.domain.model.Rank
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.roundToInt

/** What of a picture is drawn: the lifter moves on his own in the panel of a new rank. */
internal enum class LevelLayer { ALL, GROUND, MAN }

/** [isNight] is false for all levels that look the same in both editions. */
private data class LevelPictureKey(
    val rank: Rank, val view: LevelView, val layer: LevelLayer, val isNight: Boolean, val widthPx: Int, val heightPx: Int, val density: Float, val roomPx: Float
)

/** The finished pictures, each drawn once per size: scrolling only copies them. */
private object LevelPictures {
    private const val MAX_BYTES = 32 * 1024 * 1024

    private val pictures = object : LruCache<LevelPictureKey, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: LevelPictureKey, value: Bitmap) = value.allocationByteCount
    }

    fun of(key: LevelPictureKey, colors: MangaColors, assets: AssetManager): Bitmap =
        pictures.get(key) ?: draw(key, colors, assets).also { pictures.put(key, it) }

    private fun draw(key: LevelPictureKey, colors: MangaColors, assets: AssetManager): Bitmap {
        val bitmap = Bitmap.createBitmap(key.widthPx, key.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val width = key.widthPx.toFloat()
        val height = key.heightPx.toFloat()
        if (key.layer != LevelLayer.MAN) drawLevelBackground(canvas, width, height, key.density, key.rank.stage, colors)
        val place = key.view.place(width, height, key.roomPx)
        // Not kept: only the finished picture is.
        if (key.layer != LevelLayer.GROUND) assets.lifter(levelFile(key.rank, key.isNight), place.size)?.let { lifter ->
            val target = RectF(place.left, place.top, place.left + place.size, place.top + place.size)
            canvas.drawBitmap(lifter, null, target, Paint(Paint.FILTER_BITMAP_FLAG))
            lifter.recycle()
        }
        bitmap.prepareToDraw()
        return bitmap
    }

    /** Null = the file can't be read: then there's only the background. */
    private fun AssetManager.lifter(file: String, drawnPx: Float): Bitmap? = runCatching {
        val options = BitmapFactory.Options().apply { inSampleSize = levelSampleSize(drawnPx) }
        open(file).use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()
}

/** The finished picture for a box of [size]; at least 1 px wide and high. */
internal fun levelPicture(
    rank: Rank, view: LevelView, layer: LevelLayer, size: Size, density: Float, roomPx: Float, colors: MangaColors, assets: AssetManager
): ImageBitmap {
    val isNight = colors.isNight && rank.stage.hasTwoEditions
    val key = LevelPictureKey(rank, view, layer, isNight, size.width.roundToInt(), size.height.roundToInt(), density, roomPx)
    return LevelPictures.of(key, colors, assets).asImageBitmap()
}

/**
 * The lifter with the body and the plates of [rank]: only for the level of the user, never for an exercise (that is [ExercisePicture]).
 * [view] = all of him, or close. [isFramed] = the picture reaches the edge of a `cutBox(clip = true)`: what [view] shows keeps
 * [FrameRoom] from it. Decoration: no content description. No graphics layer, and he's there in the first frame, so he also
 * comes out in a share card.
 */
@Composable
fun LevelHero(rank: Rank, modifier: Modifier = Modifier, view: LevelView = LevelView.WHOLE, isFramed: Boolean = false) {
    val colors = LocalManga.current
    val assets = LocalContext.current.assets
    Spacer(modifier.clipDrawing().drawWithCache {
        val roomPx = if (isFramed) minOf(FrameRoom.toPx(), size.minDimension / 6) else 0f
        val picture = if (size.width.roundToInt() <= 0 || size.height.roundToInt() <= 0) null
        else levelPicture(rank, view, LevelLayer.ALL, size, density, roomPx, colors, assets)
        onDrawBehind { picture?.let { drawImage(it) } }
    })
}

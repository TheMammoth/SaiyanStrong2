package com.zudon.app.presentation.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.zudon.app.domain.model.DrawingLayer
import com.zudon.app.domain.model.DrawingSide
import com.zudon.app.domain.model.DrawingTone
import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.ceil

/** The drawings of the exercises; null = still loading, or the file is broken. */
val LocalExerciseArt = compositionLocalOf<ExerciseArtBook?> { null }

/** Turns a drawing into paths the first time it's shown and keeps them. */
class ExerciseArtBook(private val drawings: ExerciseDrawings) {
    private enum class View { START, FINISH, TILE }

    private val drawn = HashMap<Pair<String, View>, List<DrawnLayer>>()

    /** The exercise's own drawing, or the one its pose takes. Null = the plate. */
    private fun nameOf(art: LiftArt): String? =
        listOf(art.exerciseId, art.pose.exerciseId).firstNotNullOfOrNull { id -> drawings.exercises[id]?.takeIf { it in drawings.drawings } }

    /** [side] null = the main picture. Returns null for the plate. */
    internal fun layersOf(art: LiftArt, side: DrawingSide?): List<DrawnLayer>? {
        val name = nameOf(art) ?: return null
        return layersOf(
            name,
            when (side ?: drawings.drawings.getValue(name).main) {
                DrawingSide.START -> View.START
                DrawingSide.FINISH -> View.FINISH
            }
        )
    }

    @Synchronized // the opening of a recap gets its drawings ready in the background
    private fun layersOf(name: String, view: View): List<DrawnLayer> = drawn.getOrPut(name to view) {
        val drawing = drawings.drawings.getValue(name)
        val layers = when (view) {
            View.START -> drawing.start
            View.FINISH -> drawing.finish
            View.TILE -> drawing.tile
        }
        runCatching { layers.map(::drawnLayer) }.getOrDefault(emptyList())
    }

    /** Where the man and his weights are at the start and at the finish together. */
    internal fun manBounds(art: LiftArt): Rect? = DrawingSide.entries
        .flatMap { layersOf(art, it).orEmpty() }.filter { it.tone != DrawingTone.MACHINE }.map { it.path.getBounds() }
        .reduceOrNull { all, one -> Rect(minOf(all.left, one.left), minOf(all.top, one.top), maxOf(all.right, one.right), maxOf(all.bottom, one.bottom)) }

    private val pictures = PictureShelf<PictureKey>(MAX_PICTURES)
    private val men = PictureShelf<ManKey>(MAX_MEN)
    private val tiles = PictureShelf<TileKey>(MAX_TILES)

    /** The finished picture for a card in a long list, drawn once: scrolling only copies it. Only on the main thread. */
    internal fun pictureOf(key: PictureKey, density: Density, draw: DrawScope.() -> Unit): ImageBitmap = pictures.getOrPut(key) {
        // Solid colours only, so half the memory is enough.
        pictureOf(key.widthPx, key.heightPx, isSolid = true, density, draw)
    }

    /** The man of a small dark tile on nothing, drawn once. Null = the plate. Only on the main thread. */
    internal fun tileOf(art: LiftArt, widthPx: Int, heightPx: Int, density: Density, draw: DrawScope.(List<DrawnLayer>) -> Unit): ImageBitmap? {
        val name = nameOf(art) ?: return null
        return tiles.getOrPut(TileKey(name, widthPx, heightPx)) {
            pictureOf(widthPx, heightPx, isSolid = false, density) { draw(layersOf(name, View.TILE)) }
        }
    }

    /**
     * The lifter of a big picture on nothing, drawn once: his paths have too many points for every frame of a list.
     * [colors] null = on red. Null = the plate. Only on the main thread.
     */
    internal fun manOf(
        art: LiftArt, side: DrawingSide?, colors: MangaColors?, size: Size, density: Density, draw: DrawScope.(List<DrawnLayer>) -> Unit
    ): ImageBitmap? {
        val layers = layersOf(art, side) ?: return null
        val key = ManKey(art, side, colors, ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))
        return men.getOrPut(key) { pictureOf(key.widthPx, key.heightPx, isSolid = false, density) { draw(layers) } }
    }

    private companion object {
        const val MAX_MEN = 12
        const val MAX_PICTURES = 32
        const val MAX_TILES = 60
    }
}

/** Keeps the [max] pictures that were used last. */
private class PictureShelf<Key>(private val max: Int) : LinkedHashMap<Key, ImageBitmap>(max, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>) = size > max
}

internal fun pictureOf(widthPx: Int, heightPx: Int, isSolid: Boolean, density: Density, draw: DrawScope.() -> Unit): ImageBitmap {
    val picture = ImageBitmap(widthPx, heightPx, if (isSolid) ImageBitmapConfig.Rgb565 else ImageBitmapConfig.Argb8888, hasAlpha = !isSolid)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), Size(widthPx.toFloat(), heightPx.toFloat()), draw)
    return picture
}

internal data class PictureKey(val art: LiftArt, val isPr: Boolean, val background: Color, val widthPx: Int, val heightPx: Int)

private data class ManKey(val art: LiftArt, val side: DrawingSide?, val colors: MangaColors?, val widthPx: Int, val heightPx: Int)

private data class TileKey(val name: String, val widthPx: Int, val heightPx: Int)

internal data class DrawnCircle(val center: Offset, val radius: Float)

internal class DrawnLayer(val path: Path, val tone: DrawingTone, val rings: List<DrawnCircle>, val dots: List<DrawnCircle>)

private fun drawnLayer(layer: DrawingLayer) = DrawnLayer(
    PathParser().parsePathString(layer.path).toPath(), layer.tone, layer.rings.map(::drawnCircle), layer.dots.map(::drawnCircle)
)

private fun drawnCircle(numbers: List<Float>) = DrawnCircle(Offset(numbers[0], numbers[1]), numbers[2])

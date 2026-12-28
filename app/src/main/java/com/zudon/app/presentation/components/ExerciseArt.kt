package com.zudon.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.DrawingSide
import com.zudon.app.domain.model.DrawingTone
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import com.zudon.app.presentation.theme.MangaNight
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Half of it is outside the shape: the line that keeps an arm apart from the body. */
private val OUTLINE_STROKE = Stroke(6f, join = StrokeJoin.Round)
private val TILE_STROKE = Stroke(5f, join = StrokeJoin.Round)
/** The white edge around everything on red. */
private val RED_EDGE_STROKE = Stroke(12f, join = StrokeJoin.Round)
private val RING_STROKE = Stroke(2.4f)
/** The part of a `tile` drawing that is shown: a bit more than the man. */
private const val TILE_WIDTH = 244f
private const val TILE_HEIGHT = 252f
private const val TILE_TOP = -250f
/** The least room around him; the frame of a tile lies over a part of it. */
private val TileAir = 6.dp

/** False only for the plate. */
private val LiftArt.hasLifter: Boolean get() = exerciseId != null || pose.exerciseId != null

/**
 * The picture of an exercise: on speed lines, or [dark] in both editions for a small tile next to text.
 * [side] null = the main picture. Decoration: no content description.
 */
@Composable
fun ExercisePicture(art: LiftArt, modifier: Modifier = Modifier, side: DrawingSide? = null, dark: Boolean = false) {
    if (dark) return DarkTile(art, modifier)
    val book = LocalExerciseArt.current
    val isLoading = book == null && art.hasLifter
    val colors = LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val lines = speedLinesPath(size)
        val man = book?.manOf(art, side, colors, size, this) { drawLayers(it, colors) }
        onDrawBehind {
            drawRect(colors.panel)
            drawPath(lines, colors.ink)
            if (man != null) drawImage(man) else if (!isLoading) drawPlate(fill = colors.ink, outline = colors.panel)
        }
    })
}

/** The whole man in the middle of the tile, however high it is. */
@Composable
private fun DarkTile(art: LiftArt, modifier: Modifier) {
    val book = LocalExerciseArt.current
    val isLoading = book == null && art.hasLifter
    Spacer(modifier.clipDrawing().drawWithCache {
        val air = 2 * TileAir.toPx()
        val scale = minOf((size.width - air) / TILE_WIDTH, (size.height - air) / TILE_HEIGHT)
        val picture = if (scale <= 0f) null else book?.tileOf(art, ceil(TILE_WIDTH * scale).toInt(), ceil(TILE_HEIGHT * scale).toInt(), this) { layers ->
            withTransform({
                scale(scale, scale, pivot = Offset.Zero)
                translate(TILE_WIDTH / 2, -TILE_TOP)
            }) { paintLayers(layers, TILE_STROKE) { tone -> tone.colorsOn(MangaNight, line = MangaNight.paper) } }
        }
        onDrawBehind {
            drawRect(MangaNight.paper)
            when {
                // Whole pixels: a copy between two pixels is blurred.
                picture != null -> drawImage(
                    picture, Offset(((size.width - picture.width) / 2).roundToInt().toFloat(), ((size.height - picture.height) / 2).roundToInt().toFloat())
                )
                !isLoading && scale > 0f -> drawDarkPlate()
            }
        }
    })
}

/** [fill] of a part and the [line] around it; null = no line. */
private class ToneColors(val fill: Color, val line: Color?)

private fun DrawingTone.colorsOn(colors: MangaColors, line: Color = colors.panel) = when (this) {
    DrawingTone.BODY -> ToneColors(colors.ink, line)
    DrawingTone.MACHINE -> ToneColors(colors.machine, line)
    DrawingTone.HELPER -> ToneColors(colors.helper, line = null)
    DrawingTone.MUSCLE -> ToneColors(colors.muscle, line = null)
}

private fun DrawScope.drawLayers(layers: List<DrawnLayer>, colors: MangaColors) = onArt { paintLayers(layers, OUTLINE_STROKE) { it.colorsOn(colors) } }

/** The layers as they are in the file, without the background: in the units and at the place of the caller. */
internal fun DrawScope.paintLayers(layers: List<DrawnLayer>, colors: MangaColors) = paintLayers(layers, OUTLINE_STROKE) { it.colorsOn(colors) }

private fun DrawScope.paintLayers(layers: List<DrawnLayer>, outline: Stroke, colorsOf: (DrawingTone) -> ToneColors) = layers.forEach { layer ->
    val tone = colorsOf(layer.tone)
    tone.line?.let { drawPath(layer.path, it, style = outline) }
    drawPath(layer.path, tone.fill)
    layer.rings.forEach { drawCircle(tone.line ?: tone.fill, it.radius, it.center, style = RING_STROKE) }
    layer.dots.forEach { drawCircle(tone.line ?: tone.fill, it.radius, it.center) }
}

/** Without the muscles: red on red can't be seen. */
private fun DrawScope.drawRedLayers(allLayers: List<DrawnLayer>) = onArt {
    val layers = allLayers.filter { !it.tone.isOnBody }
    layers.forEach { drawPath(it.path, FullColour.White, style = RED_EDGE_STROKE) }
    paintLayers(layers, OUTLINE_STROKE) { tone ->
        when (tone) {
            DrawingTone.BODY, DrawingTone.HELPER, DrawingTone.MUSCLE -> ToneColors(FullColour.Line, FullColour.White)
            DrawingTone.MACHINE -> ToneColors(FullColour.White, FullColour.Line)
        }
    }
}

/** Only the pale outline of the lifter, on the help lines of a sketch: for an empty page. */
@Composable
fun SketchPicture(art: LiftArt, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val layers = LocalExerciseArt.current?.layersOf(art, null).orEmpty().filter { !it.tone.isOnBody }
    Spacer(modifier.clipDrawing().drawWithCache {
        val line = 1.dp.toPx()
        val middle = Offset(size.width / 2f, size.height / 2f)
        onDrawBehind {
            drawRect(colors.panel)
            drawLine(colors.muted, Offset(0f, middle.y), Offset(size.width, middle.y), line)
            drawLine(colors.muted, Offset(middle.x, 0f), Offset(middle.x, size.height), line)
            drawCircle(colors.muted, size.height * 0.24f, middle, style = Stroke(line))
            onArt { paintLayers(layers, OUTLINE_STROKE) { ToneColors(colors.panel, colors.muted) } }
        }
    })
}

/**
 * The lifter for a red panel, without a background, the same in both editions: black with a white edge. The machine is
 * white with a black line, because its grey can't be seen on red.
 */
@Composable
fun RedLifter(art: LiftArt, modifier: Modifier = Modifier) {
    val book = LocalExerciseArt.current
    val isLoading = book == null && art.hasLifter
    Spacer(modifier.clipDrawing().drawWithCache {
        val man = book?.manOf(art, side = null, colors = null, size, this) { drawRedLayers(it) }
        onDrawBehind { if (man != null) drawImage(man) else if (!isLoading) drawPlate(fill = FullColour.Line, outline = FullColour.White) }
    })
}

/** A picture that fills its box: [ExercisePicture], or the red one for a PR. */
@Composable
fun LiftScene(art: LiftArt, isPr: Boolean, modifier: Modifier = Modifier) {
    if (!isPr) return ExercisePicture(art, modifier)
    Box(modifier.background(LocalManga.current.red)) {
        SpeedLines(Modifier.matchParentSize(), FullColour.Line)
        RedLifter(art, Modifier.matchParentSize())
    }
}

/**
 * The picture on a card in a long list, the same in both editions: white on black, or black on red with a PR. It's made
 * once at [width] × [height] and then fills its box, whatever the height of the card; what doesn't fit is cut off.
 */
@Composable
fun CardPicture(art: LiftArt, isPr: Boolean, width: Dp, height: Dp, modifier: Modifier = Modifier) {
    val book = LocalExerciseArt.current
    val background = if (isPr) LocalManga.current.red else MangaNight.paper
    Spacer(modifier.clipDrawing().drawWithCache {
        val key = PictureKey(art, isPr, background, width.roundToPx(), height.roundToPx())
        val picture = book?.pictureOf(key, this) { drawCardPicture(isPr, background, book.layersOf(art, null)) }
        onDrawBehind {
            if (picture == null) return@onDrawBehind drawRect(background)
            val scale = maxOf(size.width / picture.width, size.height / picture.height)
            val shown = IntSize(ceil(picture.width * scale).toInt(), ceil(picture.height * scale).toInt())
            // Cut off at the sides and at the top: the lifter keeps the floor.
            drawImage(picture, dstOffset = IntOffset(((size.width - shown.width) / 2).toInt(), (size.height - shown.height).toInt()), dstSize = shown)
        }
    })
}

private fun DrawScope.drawCardPicture(isPr: Boolean, background: Color, layers: List<DrawnLayer>?) {
    drawRect(background)
    drawPath(speedLinesPath(size), if (isPr) FullColour.Line else MangaNight.ink)
    when {
        layers == null -> if (isPr) drawPlate(fill = FullColour.Line, outline = FullColour.White) else drawDarkPlate()
        isPr -> drawRedLayers(layers)
        else -> drawLayers(layers, MangaNight)
    }
}

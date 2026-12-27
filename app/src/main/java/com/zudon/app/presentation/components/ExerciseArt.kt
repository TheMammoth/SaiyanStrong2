package com.zudon.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.DrawingLayer
import com.zudon.app.domain.model.DrawingSide
import com.zudon.app.domain.model.DrawingTone
import com.zudon.app.domain.model.ExerciseDrawings
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.movingModelOf
import com.zudon.app.presentation.theme.FullColour
import com.zudon.app.presentation.theme.LocalManga
import androidx.compose.ui.graphics.Color
import com.zudon.app.presentation.theme.MangaColors
import com.zudon.app.presentation.theme.MangaNight
import com.zudon.app.presentation.theme.ZudonType

/** Half of it is outside the shape: the line that keeps an arm apart from the body. */
private val OUTLINE_STROKE = Stroke(6f, join = StrokeJoin.Round)
/** The white edge around everything on red. */
private val RED_EDGE_STROKE = Stroke(12f, join = StrokeJoin.Round)
private val RING_STROKE = Stroke(2.4f)
private const val ART_RATIO = ART_WIDTH / ART_HEIGHT
/** Below this, start and finish stand one under the other. */
private val MIN_PAIR_WIDTH = 280.dp
/** The moving man: width to height, and never higher than this. */
private const val MOVING_RATIO = 1.1f
private val MaxMovingHeight = 320.dp

/** The drawings of the exercises; null = still loading, or the file is broken. */
val LocalExerciseArt = compositionLocalOf<ExerciseArtBook?> { null }

/** Turns a drawing into paths the first time it's shown and keeps them. */
class ExerciseArtBook(private val drawings: ExerciseDrawings) {
    private val drawn = HashMap<Pair<String, DrawingSide>, List<DrawnLayer>>()

    /** [side] null = the main picture. Returns null for an exercise without its own drawing. */
    @Synchronized // the opening of a recap gets its drawings ready in the background
    internal fun layersOf(exerciseId: Int, side: DrawingSide?): List<DrawnLayer>? {
        val drawing = drawings.of(exerciseId) ?: return null
        val shownSide = side ?: drawing.main
        return drawn.getOrPut(drawings.exercises.getValue(exerciseId) to shownSide) {
            val layers = when (shownSide) {
                DrawingSide.START -> drawing.start
                DrawingSide.FINISH -> drawing.finish
            }
            runCatching { layers.map(::drawnLayer) }.getOrDefault(emptyList())
        }
    }

    private val pictures = object : LinkedHashMap<PictureKey, ImageBitmap>(MAX_PICTURES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<PictureKey, ImageBitmap>) = size > MAX_PICTURES
    }

    /** The finished picture for a card in a long list, drawn once: scrolling only copies it. Only on the main thread. */
    internal fun pictureOf(key: PictureKey, density: Density, draw: DrawScope.() -> Unit): ImageBitmap = pictures.getOrPut(key) {
        // Solid colours only, so half the memory is enough.
        ImageBitmap(key.widthPx, key.heightPx, ImageBitmapConfig.Rgb565, hasAlpha = false).also { picture ->
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), Size(key.widthPx.toFloat(), key.heightPx.toFloat()), draw)
        }
    }

    private companion object {
        const val MAX_PICTURES = 32
    }
}

internal data class PictureKey(val art: LiftArt, val isPr: Boolean, val background: Color, val widthPx: Int, val heightPx: Int)

internal data class DrawnCircle(val center: Offset, val radius: Float)

internal class DrawnLayer(val path: Path, val tone: DrawingTone, val rings: List<DrawnCircle>, val dots: List<DrawnCircle>)

private fun drawnLayer(layer: DrawingLayer) = DrawnLayer(
    PathParser().parsePathString(layer.path).toPath(), layer.tone, layer.rings.map(::drawnCircle), layer.dots.map(::drawnCircle)
)

private fun drawnCircle(numbers: List<Float>) = DrawnCircle(Offset(numbers[0], numbers[1]), numbers[2])

/**
 * The picture of an exercise: on speed lines, or [dark] in both editions for a small tile next to text.
 * [side] null = the main picture. Decoration: no content description.
 */
@Composable
fun ExercisePicture(art: LiftArt, modifier: Modifier = Modifier, side: DrawingSide? = null, dark: Boolean = false) {
    val book = LocalExerciseArt.current
    val layers = art.exerciseId?.let { book?.layersOf(it, side) }
    val isLoading = art.exerciseId != null && book == null
    if (layers == null && !isLoading) {
        // Always solid ink: only the lifter with the user's level changes.
        if (dark) DarkDrawing(art.pose, modifier) else Hero(art.pose, HeroStyle.SOLID, modifier)
        return
    }
    val colors = if (dark) MangaNight else LocalManga.current
    Spacer(modifier.clipDrawing().drawWithCache {
        val lines = if (dark) null else speedLinesPath(size)
        onDrawBehind {
            drawRect(if (dark) colors.paper else colors.panel)
            lines?.let { drawPath(it, colors.ink) }
            layers?.let { drawLayers(it, colors) }
        }
    })
}

/** [fill] of a part and the [line] around it; null = no line. */
private class ToneColors(val fill: Color, val line: Color?)

private fun DrawScope.drawLayers(layers: List<DrawnLayer>, colors: MangaColors) = drawLayers(layers) { tone ->
    when (tone) {
        DrawingTone.BODY -> ToneColors(colors.ink, colors.panel)
        DrawingTone.MACHINE -> ToneColors(colors.machine, colors.panel)
        DrawingTone.MUSCLE -> ToneColors(colors.redText, line = null)
    }
}

private fun DrawScope.drawLayers(layers: List<DrawnLayer>, colorsOf: (DrawingTone) -> ToneColors) = onArt {
    layers.forEach { layer ->
        val tone = colorsOf(layer.tone)
        tone.line?.let { drawPath(layer.path, it, style = OUTLINE_STROKE) }
        drawPath(layer.path, tone.fill)
        layer.rings.forEach { drawCircle(tone.line ?: tone.fill, it.radius, it.center, style = RING_STROKE) }
        layer.dots.forEach { drawCircle(tone.line ?: tone.fill, it.radius, it.center) }
    }
}

/** Without the muscle: red on red can't be seen. */
private fun DrawScope.drawRedLayers(allLayers: List<DrawnLayer>) {
    val layers = allLayers.filter { it.tone != DrawingTone.MUSCLE }
    onArt { layers.forEach { drawPath(it.path, FullColour.White, style = RED_EDGE_STROKE) } }
    drawLayers(layers) { tone ->
        when (tone) {
            DrawingTone.BODY, DrawingTone.MUSCLE -> ToneColors(FullColour.Line, FullColour.White)
            DrawingTone.MACHINE -> ToneColors(FullColour.White, FullColour.Line)
        }
    }
}

/**
 * The lifter for a red panel, without a background, the same in both editions: black with a white edge. The machine is
 * white with a black line, because its grey can't be seen on red.
 */
@Composable
fun RedLifter(art: LiftArt, modifier: Modifier = Modifier) {
    val book = LocalExerciseArt.current
    val layers = art.exerciseId?.let { book?.layersOf(it, null) }
    val isLoading = art.exerciseId != null && book == null
    Spacer(modifier.clipDrawing().drawWithCache {
        val strokes = strokesOf(art.pose)
        val shapes = shapePaths(strokes)
        onDrawBehind {
            if (layers != null) drawRedLayers(layers) else if (!isLoading) drawHero(strokes, shapes, fill = FullColour.Line, outline = FullColour.White)
        }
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
        val picture = book?.pictureOf(key, this) { drawCardPicture(art, isPr, background, art.exerciseId?.let { book.layersOf(it, null) }) }
        onDrawBehind {
            if (picture == null) return@onDrawBehind drawRect(background)
            val scale = maxOf(size.width / picture.width, size.height / picture.height)
            val shown = IntSize(ceil(picture.width * scale).toInt(), ceil(picture.height * scale).toInt())
            // Cut off at the sides and at the top: the lifter keeps the floor.
            drawImage(picture, dstOffset = IntOffset(((size.width - shown.width) / 2).toInt(), (size.height - shown.height).toInt()), dstSize = shown)
        }
    })
}

private fun DrawScope.drawCardPicture(art: LiftArt, isPr: Boolean, background: Color, layers: List<DrawnLayer>?) {
    drawRect(background)
    drawPath(speedLinesPath(size), if (isPr) FullColour.Line else MangaNight.ink)
    when {
        layers == null -> {
            val strokes = strokesOf(art.pose)
            val shapes = shapePaths(strokes)
            if (isPr) drawHero(strokes, shapes, fill = FullColour.Line, outline = FullColour.White) else drawDarkHero(art.pose, strokes, shapes)
        }
        isPr -> drawRedLayers(layers)
        else -> drawLayers(layers, MangaNight)
    }
}

/**
 * The big drawing on the page of an exercise: a man who moves if it has a model (`movingModelOf`), else start and finish next to
 * each other, or one under the other on a narrow screen. One picture if there is no own drawing.
 */
@Composable
fun StartAndFinish(art: LiftArt, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val book = LocalExerciseArt.current
    val seed = "exercise ${art.exerciseId} picture"
    movingModelOf(art.exerciseId)?.let { model ->
        BoxWithConstraints(modifier.fillMaxWidth()) {
            val height = minOf(maxWidth / MOVING_RATIO, MaxMovingHeight)
            MovingLift(model, Modifier.fillMaxWidth().height(height).cutBox(seed, colors.panel, colors.ink, clip = true))
        }
        return
    }
    val hasOwnDrawing = art.exerciseId != null && (book == null || book.layersOf(art.exerciseId, null) != null)
    if (!hasOwnDrawing) {
        ExercisePicture(art, modifier.fillMaxWidth().height(190.dp).cutBox(seed, colors.panel, colors.ink, clip = true))
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth < MIN_PAIR_WIDTH) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DrawingSide.entries.forEach { side ->
                    Column {
                        ExercisePicture(
                            art, Modifier.fillMaxWidth().aspectRatio(ART_RATIO).cutBox("$seed $side", colors.panel, colors.ink, clip = true), side
                        )
                        SideLabel(side, Modifier.fillMaxWidth())
                    }
                }
            }
        } else Column {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).cutBox(seed, colors.panel, colors.ink, clip = true)) {
                ExercisePicture(art, Modifier.weight(1f).aspectRatio(ART_RATIO), DrawingSide.START)
                Box(Modifier.width(3.dp).fillMaxHeight().background(colors.ink))
                ExercisePicture(art, Modifier.weight(1f).aspectRatio(ART_RATIO), DrawingSide.FINISH)
            }
            Row(Modifier.fillMaxWidth()) { DrawingSide.entries.forEach { SideLabel(it, Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun SideLabel(side: DrawingSide, modifier: Modifier) = Text(
    when (side) {
        DrawingSide.START -> "Start"
        DrawingSide.FINISH -> "Finish"
    },
    style = ZudonType.Small, color = LocalManga.current.ink, textAlign = TextAlign.Center, modifier = modifier.padding(top = 6.dp)
)

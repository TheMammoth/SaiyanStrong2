package com.zudon.app.presentation.screens.recaps.opening

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.OpeningWall
import com.zudon.app.domain.model.PanelContent
import com.zudon.app.domain.util.OpeningPlanner
import com.zudon.app.domain.util.SeededRandom
import com.zudon.app.presentation.components.ExerciseArtBook
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Draws the opening of a recap at any moment: a time in, a picture out, always the same one. All panels are finished pictures, made by
 * [prepare]. Works on every canvas, on the screen or for a video. The model is docs/opening/preview.html.
 */
class OpeningPainter private constructor(
    private val plan: OpeningPlan, private val layout: OpeningLayout, private val wall: OpeningWall, private val title: OpeningTitle,
    private val background: Bitmap,
    /** By the place in [OpeningPlanner.panelsOf]; null = only on the wall. */
    private val pictures: List<Bitmap?>,
    /** Small copies for the wall and the letters: many are drawn at once. */
    private val small: List<Bitmap?>,
) {
    private val times = plan.times
    private val picturePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val target = RectF()

    /** One page that flies in. The numbers are always the same for the same page. */
    private class Flight(index: Int, val picture: Bitmap, val at: Float, next: Float, val isRecord: Boolean) {
        private val random = SeededRandom(index * 31 + 5)
        val gap = next - at
        val duration = min(0.3f, max(0.085f, gap * 0.8f))
        val tilt = (random.next() - 0.5f) * 0.16f * if (index == 0 || isRecord) 0.3f else 1f
        val offsetX = (random.next() - 0.5f) * 36
        val offsetY = (random.next() - 0.5f) * 70
        /** From below, from the right, from the left. */
        val fromX = when (index % 3) { 0 -> 0f; 1 -> 1f; else -> -1f }
        val fromY = if (index % 3 == 0) 1f else 0f
    }

    private val flights: List<Flight> = run {
        val starts = listOf(FIRST_PAGE_AT) + times.flips + listOfNotNull(times.record)
        val pages = plan.pages.indices.map { pictures[it]!! } + if (plan.record != null) listOf(pictures.last()!!) else emptyList()
        pages.mapIndexed { index, picture -> Flight(index, picture, starts[index], starts.getOrElse(index + 1) { times.wall }, index > plan.pages.lastIndex) }
    }

    /** [canvas] has the size of the [OpeningLayout] it was prepared for. */
    fun draw(canvas: Canvas, seconds: Float) = onPage(canvas) {
        val after = seconds - times.hit
        when {
            seconds < times.wall -> drawFlights(canvas, seconds)
            seconds < times.morph -> drawWall(canvas, seconds)
            else -> {
                val shake = if (after >= 0) exp(-after * 7) * 26 else 0f
                canvas.translate(sin(seconds * 91) * shake, cos(seconds * 77) * shake)
                if (after < 0) drawMorph(canvas, (seconds - times.morph) / (times.hit - times.morph)) else {
                    title.drawCracks(canvas, after)
                    val solid = (after / 0.35f).coerceAtMost(1f)
                    title.pressed(canvas, after) {
                        title.drawSolid(canvas)
                        if (solid < 1f) title.inLetters(canvas, 1 - solid) { drawTiles(canvas, 1f) }
                    }
                }
                drawOnTop(canvas, after)
            }
        }
    }

    /** For somebody who doesn't want movement: the last picture, with the letters still made of panels. */
    fun drawStill(canvas: Canvas) = onPage(canvas) {
        val after = times.end - times.hit
        title.drawCracks(canvas, after)
        title.drawEdge(canvas)
        title.inLetters(canvas, 1f) { drawTiles(canvas, 1f) }
        drawOnTop(canvas, after)
    }

    /** Only the paper, for the picture after the opening in a video. */
    fun drawPaper(canvas: Canvas) = canvas.drawBitmap(background, 0f, 0f, null)

    private inline fun onPage(canvas: Canvas, draw: () -> Unit) {
        drawPaper(canvas)
        canvas.save()
        canvas.scale(layout.scale, layout.scale)
        draw()
        canvas.restore()
    }

    private fun drawOnTop(canvas: Canvas, after: Float) {
        title.drawBar(canvas, after)
        title.drawWord(canvas, after)
        title.drawNumber(canvas, after)
    }

    /** The last pages lie on a pile. */
    private fun drawFlights(canvas: Canvas, seconds: Float) {
        val last = flights.indexOfLast { seconds >= it.at - 0.001f }.coerceAtLeast(0)
        for (index in max(0, last - PILE + 1)..last) {
            val flight = flights[index]
            val since = max(0f, seconds - flight.at)
            val landed = slowingDown(min(1f, since / flight.duration))
            val push = 1 + 0.07f * min(1f, since / max(flight.gap, 0.4f))
            val zoom = if (flight.isRecord) mix(1.25f, 1f, landed) else 1f
            drawPicture(
                canvas, flight.picture,
                x = layout.width / 2 + flight.fromX * (1 - landed) * layout.width * 1.25f + flight.offsetX,
                y = layout.height / 2 + flight.fromY * (1 - landed) * layout.height * 1.0156f + flight.offsetY,
                width = layout.panelWidth * PAGE_ZOOM * push * zoom,
                turn = flight.tilt + (1 - landed) * 0.35f * if (flight.fromX != 0f) flight.fromX else 0.4f
            )
        }
    }

    /** The camera goes back from the last page until the whole wall is there. */
    private fun drawWall(canvas: Canvas, seconds: Float) {
        val back = slowFastSlow(((seconds - times.wall) / (times.morph - times.wall - 0.12f)).coerceIn(0f, 1f))
        val zoom = mix(wall.columns * 1.02f, 1f, back)
        val width = layout.cellWidth(wall) * zoom
        val height = width * layout.panelRatio
        for (cell in wall.cells) {
            val x = layout.width / 2 + (cell.x - wall.middleX) * width
            val y = layout.height / 2 + (cell.y - wall.middleY) * height
            if (x < -width || x > layout.width + width || y < -height || y > layout.height + height) continue
            val copy = small[cell.panel]
            val isBig = copy == null || width * layout.scale > copy.width * 1.3f
            drawPicture(canvas, (if (isBig) pictures[cell.panel] else null) ?: copy ?: continue, x, y, width * 0.99f, cell.tilt * back)
        }
    }

    /** The panels move into the letters: first all of them loose, then only what is inside the letters. */
    private fun drawMorph(canvas: Canvas, share: Float) {
        val inLetters = ((share - 0.6f) / 0.18f).coerceIn(0f, 1f)
        if (inLetters < 1f) drawTiles(canvas, share, alpha = 1 - inLetters)
        if (inLetters <= 0f) return
        title.drawEdge(canvas, inLetters)
        title.inLetters(canvas, inLetters) { drawTiles(canvas, share) }
    }

    /** [share] 0 = on the wall, 1 = in the letters. */
    private fun drawTiles(canvas: Canvas, share: Float, alpha: Float = 1f) {
        val cellWidth = layout.cellWidth(wall)
        val cellHeight = cellWidth * layout.panelRatio
        for (tile in title.tiles) {
            val moved = slowFastSlow(((share - tile.delay * 0.18f) / 0.62f).coerceIn(0f, 1f))
            val fromX = layout.width / 2 + (tile.cell.x - wall.middleX) * cellWidth
            val fromY = layout.height / 2 + (tile.cell.y - wall.middleY) * cellHeight
            val picture = small[tile.cell.panel] ?: continue
            drawPicture(
                canvas, picture, mix(fromX, tile.x, moved), mix(fromY, tile.y, moved) - arc(moved) * 60 * tile.delay,
                mix(cellWidth, title.tileWidth * 1.06f, moved), arc(moved) * tile.turn, alpha
            )
        }
    }

    /** [x], [y] = its middle, [turn] in radians. */
    private fun drawPicture(canvas: Canvas, picture: Bitmap, x: Float, y: Float, width: Float, turn: Float, alpha: Float = 1f) {
        val height = width * layout.panelRatio
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(degrees(turn))
        target.set(-width / 2, -height / 2, width / 2, height / 2)
        picturePaint.alpha = (alpha * 255).toInt()
        canvas.drawBitmap(picture, null, target, picturePaint)
        canvas.restore()
    }

    companion object {
        private const val FIRST_PAGE_AT = -0.3f
        private const val PILE = 6
        private const val PAGE_ZOOM = 1.22f
        /** All big pictures together; with more of them each one is a bit less sharp. */
        private const val MAX_PICTURE_BYTES = 48_000_000f
        /** The first page and the PR stay long enough to look at them. */
        private const val SHARP = 1.5f

        /** Makes all pictures, on all cores and never on the main thread. Can be cancelled between two pictures. */
        suspend fun prepare(plan: OpeningPlan, layout: OpeningLayout, colors: MangaColors, typeface: Typeface, book: ExerciseArtBook): OpeningPainter =
            withContext(Dispatchers.Default) {
                val panels = OpeningPlanner.panelsOf(plan)
                val wall = OpeningPlanner.wallOf(plan, layout.isWide)
                fun painter() = OpeningPanelPainter(layout, colors, typeface, book)
                // First every drawing once: each is turned into paths a single time.
                panels.forEach { panel ->
                    ensureActive()
                    val content = panel.content
                    if (content is PanelContent.Lift) book.layersOf(content.art, content.side)
                }
                val isFlying = { index: Int -> index <= plan.pages.lastIndex || panels[index] === plan.record }
                val onePicture = layout.panelWidth * layout.panelHeight * 4
                val resolution = min(1f, sqrt(MAX_PICTURE_BYTES / (panels.indices.count(isFlying) * onePicture)))
                val sharp = min(SHARP, max(1f, layout.scale))
                val smallResolution = layout.cellWidth(wall) * layout.scale / layout.panelWidth
                val onWall = wall.cells.map { it.panel }.toSet()
                val background = async { backgroundOf(layout, colors) }
                val title = async { OpeningTitle(plan, layout, wall, colors, typeface) }
                val pictures = panels.mapIndexed { index, panel ->
                    async { if (isFlying(index)) painter().picture(panel, if (index == 0 || panel === plan.record) sharp else resolution) else null }
                }
                val small = panels.mapIndexed { index, panel -> async { if (index in onWall) painter().picture(panel, smallResolution) else null } }
                OpeningPainter(plan, layout, wall, title.await(), background.await(), pictures.awaitAll(), small.awaitAll())
            }

        /** Paper with dots that get bigger towards the top and the bottom. */
        private fun backgroundOf(layout: OpeningLayout, colors: MangaColors): Bitmap {
            val bitmap = Bitmap.createBitmap(layout.widthPx, layout.heightPx, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            Canvas(bitmap).apply {
                drawPaint(paint.colored(colors.paper))
                scale(layout.scale, layout.scale)
                paint.colored(colors.ink, alpha = 0.1f)
                val middle = layout.height / 2
                for (row in 0..(layout.height / DOT_GAP).toInt()) {
                    val y = row * DOT_GAP
                    val radius = 4.2f * abs(y - middle) / middle
                    if (radius <= 0.5f) continue
                    for (column in 0..(layout.width / DOT_GAP).toInt()) drawCircle(column * DOT_GAP + row % 2 * 7, y, radius, paint)
                }
            }
            bitmap.prepareToDraw()
            return bitmap
        }

        private const val DOT_GAP = 14f
    }
}

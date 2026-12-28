package com.zudon.app.presentation.screens.recaps.opening

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.zudon.app.R
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.OpeningWall
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.util.SeededRandom
import com.zudon.app.presentation.theme.MangaColors
import com.zudon.app.util.WeightFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** [words] = sound words and numbers. [logo] = only the letters ZUDON: the panels are fitted into those. */
class OpeningFonts(val words: Typeface, val logo: Typeface) {
    companion object {
        fun load(context: Context): OpeningFonts? {
            val words = ResourcesCompat.getFont(context, R.font.potta_one) ?: return null
            val logo = ResourcesCompat.getFont(context, R.font.dela_gothic_one) ?: return null
            return OpeningFonts(words, logo)
        }
    }
}

/** The place of a small panel in the letters, in units of the screen. [cell] = where it comes from in the wall. */
internal class LetterTile(val x: Float, val y: Float, val cell: OpeningWall.Cell, val delay: Float, val turn: Float)

/**
 * The letters ZUDON and what happens on them after the hit: cracks, bar, sound word, number. [after] is always the time since the hit in
 * seconds, below 0 before it. All drawing starts in the units of the screen ([OpeningLayout.width]).
 */
internal class OpeningTitle(private val plan: OpeningPlan, private val layout: OpeningLayout, private val wall: OpeningWall, private val colors: MangaColors, private val fonts: OpeningFonts) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.words; textAlign = Paint.Align.CENTER; strokeJoin = Paint.Join.ROUND }
    private val logo = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = fonts.logo }
    private val middle = layout.titleMiddle

    // From here in the units of the title, as in the preview.
    private val rows: List<Path>
    private val ground: Float
    /** The bar lies here. */
    private val barY: Float
    private val barHalf = if (layout.isWide) 560f else 345f
    private val lettersTop: Float

    init {
        if (layout.isWide) {
            val size = fitted("ZUDON", 430f, 1_240f, logo)
            lettersTop = 243f
            ground = lettersTop + size * CAP_HEIGHT
            rows = listOf(letters("ZUDON", size, ground))
        } else {
            val first = fitted("ZU", 430f, 640f, logo)
            val second = fitted("DON", 430f, 660f, logo)
            val firstY = 300 + first * 0.72f
            lettersTop = firstY - first * CAP_HEIGHT
            ground = firstY + second * 0.95f
            rows = listOf(letters("ZU", first, firstY), letters("DON", second, ground))
        }
        barY = lettersTop - 66
    }

    private val toScreen = Matrix().apply { setScale(layout.titleScale, layout.titleScale); postTranslate(layout.titleLeft, layout.titleTop) }
    private val screenRows = rows.map { row -> Path(row).apply { transform(toScreen) } }
    private val allLetters = Path().apply { screenRows.forEach(::addPath) }
    private val groundOnScreen = layout.titleTop + ground * layout.titleScale

    /** Width of a panel in the letters. */
    val tileWidth: Float
    val tiles: List<LetterTile>

    init {
        val width = (if (plan.kind == RecapKind.WEEK) 52f else 40f) * sqrt(1.25f / layout.panelRatio)
        tileWidth = width * layout.titleScale
        tiles = tilesOf(width, width * layout.panelRatio)
    }

    private class Crack(val x: FloatArray, val y: FloatArray, val width: Float)

    private val cracks = cracksOf(SeededRandom(if (plan.kind == RecapKind.WEEK) 31 else 91))

    private fun fitted(word: String, size: Float, maxWidth: Float, paint: Paint = text): Float {
        paint.textSize = size
        return size * min(1f, maxWidth / paint.measureText(word))
    }

    private fun letters(word: String, size: Float, baseline: Float) = Path().also {
        logo.textSize = size
        logo.getTextPath(word, 0, word.length, middle - logo.measureText(word) / 2, baseline, it)
    }

    /** A grid over the letters; only places with a piece of a letter in them get a panel. */
    private fun tilesOf(width: Float, height: Float): List<LetterTile> {
        val random = SeededRandom(if (plan.kind == RecapKind.WEEK) 5 else 7)
        val top = lettersTop - 34
        val right = middle * 2
        val bottom = ground + 30
        val mask = Bitmap.createBitmap((right / MASK).toInt(), (bottom / MASK).toInt() + 1, Bitmap.Config.ARGB_8888)
        Canvas(mask).apply { scale(1f / MASK, 1f / MASK); rows.forEach { drawPath(it, Paint(Paint.ANTI_ALIAS_FLAG)) } }
        val pixels = IntArray(mask.width * mask.height).also { mask.getPixels(it, 0, mask.width, 0, 0, mask.width, mask.height) }
        fun isLetter(x: Float, y: Float): Boolean {
            val column = (x / MASK).toInt()
            val row = (y / MASK).toInt()
            return column < mask.width && row < mask.height && Color.alpha(pixels[row * mask.width + column]) > 90
        }
        val found = ArrayList<LetterTile>()
        var y = top
        while (y < bottom) {
            var x = 0f
            while (x < right) {
                if ((0 until 25).any { isLetter(x + (it % 5) * width / 5, y + (it / 5) * height / 5) }) {
                    val row = ((y - top) / (bottom - top) * wall.rows).toInt().coerceAtMost(wall.rows - 1)
                    val column = ((x + width / 2) / right * wall.columns).toInt().coerceAtMost(wall.columns - 1)
                    found += LetterTile(
                        layout.titleLeft + (x + width / 2) * layout.titleScale, layout.titleTop + (y + height / 2) * layout.titleScale,
                        wall.cells[row * wall.columns + column], delay = random.next(), turn = (random.next() - 0.5f) * 2
                    )
                }
                x += width
            }
            y += height
        }
        return found
    }

    private fun cracksOf(random: SeededRandom): List<Crack> = buildList {
        val spread = if (layout.isWide) 520f else 250f
        repeat(14) { index ->
            val base = CRACK_ANGLES[index % 7]
            val side = if (index < 7) 1f else -1f
            val x = arrayListOf(middle + side * (20 + random.next() * spread))
            val y = arrayListOf(ground + 4)
            repeat(4 + (random.next() * 4).toInt()) { step ->
                val angle = base + (if (step % 2 == 1) 1 else -1) * (0.25f + random.next() * 0.4f)
                val length = (if (base > 0.9f) 0.6f else 1f) * (46 + random.next() * 74)
                x += x.last() + side * cos(angle) * length
                y += y.last() + sin(angle) * length
                if (random.next() > 0.55f) {
                    val branch = angle + if (random.next() > 0.5f) 0.9f else -0.9f
                    add(
                        Crack(
                            floatArrayOf(x.last(), x.last() + side * cos(branch) * (24 + random.next() * 50)),
                            floatArrayOf(y.last(), y.last() + sin(branch) * (24 + random.next() * 50)), 5 + random.next() * 4
                        )
                    )
                }
            }
            add(Crack(x.toFloatArray(), y.toFloatArray(), 11 + random.next() * 12))
        }
    }

    /** What [draw] draws shows only inside the letters. */
    inline fun inLetters(canvas: Canvas, alpha: Float, draw: () -> Unit) {
        val saved = if (alpha < 1f) canvas.saveLayerAlpha(null, (alpha * 255).toInt()) else canvas.save()
        canvas.clipPath(allLetters)
        draw()
        canvas.restoreToCount(saved)
    }

    /** The edge around letters that are made of panels. */
    fun drawEdge(canvas: Canvas, alpha: Float = 1f) = screenRows.forEach { canvas.drawPath(it, line.colored(colors.ink, 14 * layout.titleScale, alpha)) }

    fun drawSolid(canvas: Canvas) = screenRows.forEach {
        canvas.drawPath(it, line.colored(colors.paper, 16 * layout.titleScale))
        canvas.drawPath(it, fill.colored(colors.ink))
    }

    /** The letters are pressed flat for a moment, down to the ground. */
    inline fun pressed(canvas: Canvas, after: Float, draw: () -> Unit) {
        canvas.save()
        canvas.scale(1f, 1 - 0.09f * exp(-after * 11) * cos(after * 30), 0f, groundOnScreen)
        draw()
        canvas.restore()
    }

    private inline fun inTitle(canvas: Canvas, draw: Canvas.() -> Unit) {
        canvas.save()
        canvas.concat(toScreen)
        canvas.draw()
        canvas.restore()
    }

    fun drawCracks(canvas: Canvas, after: Float) = inTitle(canvas) {
        val grown = (after / 0.16f).coerceIn(0f, 1f)
        for (crack in cracks) {
            val steps = crack.x.size - 1
            for (step in 1..steps) {
                val share = min(1f, grown * steps - step + 1)
                if (share <= 0) break
                val fromX = crack.x[step - 1]
                val fromY = crack.y[step - 1]
                drawLine(
                    fromX, fromY, mix(fromX, crack.x[step], share), mix(fromY, crack.y[step], share),
                    line.colored(colors.ink, crack.width * (1 - step / (steps + 2f)))
                )
            }
        }
    }

    /** It falls for 0.3 s, hits the letters at [after] = 0 and bounces. */
    fun drawBar(canvas: Canvas, after: Float) {
        val fall = ((after + 0.3f) / 0.3f).coerceIn(0f, 1f).let { it * it * it }
        if (fall <= 0) return
        val bounce = if (after > 0) -abs(sin(after * 15)) * 46 * exp(-after * 6.5f) else 0f
        val shake = if (after > 0) sin(after * 20) * 0.05f * exp(-after * 6) else 0f
        val above = -layout.titleTop / layout.titleScale - 260
        inTitle(canvas) {
            translate(middle, mix(above, barY, fall) + bounce)
            rotate(degrees(mix(-0.12f, 0.035f, fall) + shake))
            part(-barHalf, -9f, barHalf * 2, 18f)
            for (side in listOf(-1f, 1f)) {
                part(side * (barHalf - 83) - 18, -118f, 36f, 236f)
                part(side * (barHalf - 41) - 15, -118f, 30f, 236f)
                part(side * (barHalf - 115) - 9, -78f, 18f, 156f)
            }
        }
    }

    private fun Canvas.part(x: Float, y: Float, width: Float, height: Float) {
        drawRect(x, y, x + width, y + height, line.colored(colors.paper, 7f))
        drawRect(x, y, x + width, y + height, fill.colored(colors.ink))
    }

    fun drawWord(canvas: Canvas, after: Float) {
        val word = plan.hitWord ?: return
        if (after < 0) return
        val alpha = (after / 0.12f).coerceAtMost(1f)
        inTitle(canvas) {
            translate(middle - 8, barY - 52)
            rotate(degrees(-0.07f))
            val zoom = mix(1.8f, 1f, slowingDown(alpha))
            scale(zoom, zoom)
            text.textSize = 118f
            text.style = Paint.Style.STROKE
            drawText(word, 0f, 0f, text.colored(colors.paper, 24f, alpha))
            text.style = Paint.Style.FILL
            drawText(word, 0f, 0f, text.colored(colors.red, alpha = alpha))
        }
    }

    private val total = if (plan.totalKg >= 0.5) WeightFormatter.formatTotal(plan.totalKg) else "${plan.sets} sets".takeIf { plan.sets != 1 } ?: "1 set"
    private val totalSize = fitted(total, 112f, 570f)
    private val numberBox = Path().apply { moveTo(-318f, -96f); lineTo(322f, -108f); lineTo(312f, 108f); lineTo(-324f, 98f); close() }

    fun drawNumber(canvas: Canvas, after: Float) {
        val since = after - 0.45f
        if (since <= 0) return
        val shown = slowingDown((since / 0.22f).coerceAtMost(1f))
        inTitle(canvas) {
            translate(middle, ground + 210 + (1 - shown) * 140)
            rotate(degrees(-0.02f))
            drawPath(numberBox, fill.colored(colors.panel, alpha = shown))
            line.strokeJoin = Paint.Join.MITER
            drawPath(numberBox, line.colored(colors.ink, 9f, shown))
            line.strokeJoin = Paint.Join.ROUND
            text.style = Paint.Style.FILL
            text.textSize = totalSize
            val counted = if (plan.totalKg >= 0.5) WeightFormatter.formatTotal(countedKg(plan.totalKg, since / 0.7f)) else total
            drawText(counted, 0f, 16f, text.colored(colors.ink, alpha = shown))
            text.textSize = 44f
            drawText(plan.label, 0f, 78f, text.colored(colors.red, alpha = shown))
        }
    }

    private companion object {
        const val CAP_HEIGHT = 0.76f
        /** One dot of the mask of the letters = this many units. */
        const val MASK = 2f
        val CRACK_ANGLES = floatArrayOf(-0.02f, 0.12f, 0.26f, 0.42f, 0.62f, 0.95f, 1.3f)
    }
}

/** The number runs up in round steps and ends on the real one. [share] 0..1 of the time. */
internal fun countedKg(totalKg: Double, share: Float): Double {
    if (share >= 1f) return totalKg
    val step = if (totalKg >= 10_000) 100 else if (totalKg >= 1_000) 10 else 1
    return (totalKg * slowingDown(share.coerceAtLeast(0f)) / step).toLong() * step.toDouble()
}

internal fun mix(from: Float, to: Float, share: Float) = from + (to - from) * share

internal fun slowingDown(share: Float): Float = 1 - (1 - share).let { it * it * it }

internal fun slowFastSlow(share: Float): Float =
    if (share < 0.5f) 4 * share * share * share else 1 - (2 - 2 * share).let { it * it * it } / 2

internal fun arc(share: Float): Float = sin(share * PI.toFloat())

package com.zudon.app.presentation.screens.stage

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.zudon.app.R
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.HitWord
import com.zudon.app.domain.util.LevelHit
import com.zudon.app.domain.util.SeededRandom
import com.zudon.app.domain.util.hitOf
import com.zudon.app.presentation.components.heroWordColors
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

// Cracks, splinters and the sound word of docs/new_levels/preview.html. All shapes are made once; a frame only draws them.

private const val CRACK_STEPS = 6
/** How much wider the light line under a crack is, as if the shake was this many dp more. */
private const val CRACK_EDGE = 9f

/** Cracks through the old panel, from the side where the new one landed. [isWide] = that is the right side, else the bottom. */
@Composable
internal fun HitCracks(stage: ZudonStage, isWide: Boolean, seconds: () -> Float, modifier: Modifier) {
    val colors = LocalManga.current
    val hit = hitOf(stage)
    Spacer(modifier.drawWithCache {
        val steps = crackSteps(hit, SeededRandom(40 + stage.ordinal), size, isWide)
        fun lines(shake: Float) = List(CRACK_STEPS) { step ->
            Stroke((1.5f + shake * 0.16f).dp.toPx() * (1 - step / (CRACK_STEPS + 0.5f)), cap = StrokeCap.Round, join = StrokeJoin.Round)
        }
        val edge = lines(hit.shakeDp + CRACK_EDGE)
        val line = lines(hit.shakeDp)
        onDrawBehind {
            val grown = hit.crackGrowth(seconds())
            steps.forEachIndexed { step, path -> if (step / CRACK_STEPS.toFloat() < grown) drawPath(path, colors.panel, style = edge[step]) }
            steps.forEachIndexed { step, path -> if (step / CRACK_STEPS.toFloat() < grown) drawPath(path, colors.ink, style = line[step]) }
        }
    })
}

/** All cracks grow one step after the other, and a step has the same thickness in all of them: one path per step. */
private fun crackSteps(hit: LevelHit, random: SeededRandom, size: Size, isWide: Boolean): List<Path> {
    val steps = List(CRACK_STEPS) { Path() }
    // Worked out from the bottom upwards; on its side the same is turned.
    val width = if (isWide) size.height else size.width
    val height = if (isWide) size.width else size.height
    fun Path.line(x1: Float, y1: Float, x2: Float, y2: Float) {
        if (isWide) { moveTo(y1, x1); lineTo(y2, x2) } else { moveTo(x1, y1); lineTo(x2, y2) }
    }
    repeat(hit.cracks) { index ->
        var x = width * (index + 0.5f + (random.next() - 0.5f) * 0.6f) / hit.cracks
        var y = height
        val angle = -PI.toFloat() / 2 + (random.next() - 0.5f) * 1.1f
        val length = height * hit.reach * (0.65f + random.next() * 0.45f)
        steps.forEachIndexed { step, path ->
            val direction = angle + (if (step % 2 == 1) 1 else -1) * (0.25f + random.next() * 0.5f)
            val nextX = x + cos(direction) * length / CRACK_STEPS
            val nextY = y + sin(direction) * length / CRACK_STEPS
            path.line(x, y, nextX, nextY)
            val branch = random.next()
            if (branch > 0.55f) path.line(nextX, nextY, nextX + (if (branch > 0.77f) 1 else -1) * length * 0.13f, nextY - length * 0.07f)
            x = nextX
            y = nextY
        }
    }
    return steps
}

/** One splinter. Lengths in dp; [start] = its place along the edge, 0 to 1. */
private class Splinter(val angle: Float, val speed: Float, val start: Float, val size: Float, val spin: Float)

private fun splintersOf(hit: LevelHit, random: SeededRandom) = List(hit.splinters) { index ->
    Splinter(
        angle = -PI.toFloat() * (0.06f + 0.88f * (index + random.next()) / hit.splinters),
        speed = (120 + random.next() * 170) * (1 + hit.shakeDp / 16),
        start = 0.5f + (random.next() - 0.5f) * 0.8f,
        size = (5 + random.next() * 7) * (1 + hit.shakeDp / 18),
        spin = 6 * (random.next() - 0.5f)
    )
}

/**
 * Splinters and the sound word, over both panels. [newPanelStart] = where the new panel begins: from the top, or with [isWide] from
 * the left. [nameBox] = its size in px with the distance from the corner of the panel.
 */
@Composable
internal fun HitOverlay(
    stage: ZudonStage, isWide: Boolean, newPanelStart: Density.(Size) -> Float, nameBox: () -> IntSize, seconds: () -> Float, modifier: Modifier
) {
    val ink = LocalManga.current.ink
    val hit = hitOf(stage)
    val hasWord = LocalAppearance.current.soundWords
    val (wordColor, wordOutline) = heroWordColors(stage)
    val context = LocalContext.current
    val font = remember { runCatching { ResourcesCompat.getFont(context, R.font.potta_one) }.getOrNull() }
    val splinters = remember(stage) { splintersOf(hit, SeededRandom(70 + stage.ordinal)) }
    Spacer(modifier.drawWithCache {
        val start = newPanelStart(size)
        val panel = if (isWide) Size(size.width - start, size.height) else Size(size.width, size.height - start)
        val name = nameBox()
        val wordSize = HitWord.sizeDp(
            hit.wordSp.sp.toPx() / density, hit.word.length, panel.width / density, panel.height / density, name.width / density, name.height / density
        ) * density
        val word = if (hasWord && font != null && wordSize > 0f) wordPath(hit.word, wordSize, font) else null
        val wordPlace = Offset(
            size.width - HitWord.SIDE.dp.toPx() - wordSize * HitWord.MIDDLE, size.height - panel.height + HitWord.TOP.dp.toPx() + wordSize / 2
        )
        val outline = Stroke(9.dp.toPx(), join = StrokeJoin.Round)
        val flying = Path()
        onDrawBehind {
            val now = seconds()
            drawSplinters(splinters, hit.since(now) / hit.splintersS, hit.splintersS, start, isWide, ink, flying)
            val zoom = hit.wordScale(now)
            if (word != null && zoom > 0f) translate(wordPlace.x, wordPlace.y) {
                rotateRad(-0.14f, Offset.Zero) {
                    scale(zoom, Offset.Zero) {
                        drawPath(word, wordOutline, style = outline)
                        drawPath(word, wordColor)
                    }
                }
            }
        }
    })
}

/** The signs under each other; the middle of the first one is at 0, 0. */
private fun wordPath(word: String, size: Float, font: Typeface): Path {
    val paint = Paint().apply { typeface = font; textSize = size }
    val whole = Path()
    val sign = Path()
    word.forEachIndexed { index, letter ->
        val text = letter.toString()
        // 0.38 = from the line the signs stand on to their middle.
        paint.getTextPath(text, 0, 1, -paint.measureText(text) / 2, size * (index * HitWord.STEP + 0.38f), sign.asAndroidPath())
        whole.addPath(sign)
    }
    return whole
}

/** [age] 0 to 1 of the [lifeS] seconds they live. [path] is used again for every frame. */
private fun DrawScope.drawSplinters(
    splinters: List<Splinter>, age: Float, lifeS: Float, edge: Float, isWide: Boolean, color: Color, path: Path
) {
    if (age < 0 || age >= 1) return
    path.rewind()
    val flown = (1 - (1 - age).pow(2.4f)) * lifeS * density
    for (splinter in splinters) {
        val along = splinter.start * (if (isWide) size.height else size.width) + cos(splinter.angle) * splinter.speed * flown
        val away = edge + sin(splinter.angle) * splinter.speed * flown
        val x = if (isWide) away else along
        val y = (if (isWide) along else away) + 90 * age * age * density
        val big = splinter.size * (1 - age) * density
        val turn = splinter.angle + age * splinter.spin
        path.moveTo(x + cos(turn) * big * 2.2f, y + sin(turn) * big * 2.2f)
        path.lineTo(x + cos(turn + 2.3f) * big, y + sin(turn + 2.3f) * big)
        path.lineTo(x + cos(turn - 2.2f) * big * 0.8f, y + sin(turn - 2.2f) * big * 0.8f)
        path.close()
    }
    drawPath(path, color)
}

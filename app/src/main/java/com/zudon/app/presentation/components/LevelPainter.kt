package com.zudon.app.presentation.components

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.Color
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.SeededRandom
import com.zudon.app.presentation.components.LevelBrush.Companion.SIDES
import com.zudon.app.presentation.components.LevelBrush.Companion.polygon
import com.zudon.app.presentation.theme.LevelColors
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private fun buildOf(stage: ZudonStage): Build = when (stage) {
    ZudonStage.HUMAN -> Build(0.66f, 0.76f)
    ZudonStage.PEAK_HUMAN -> Build(0.84f, 0.9f)
    ZudonStage.ENHANCED_HUMAN -> Build(1.06f, 1.02f)
    ZudonStage.SUPERHUMAN -> Build(1.1f, 1.06f)
    ZudonStage.TITAN -> Build(1.5f, 1.3f)
    ZudonStage.MYTHIC, ZudonStage.PLANETARY -> Build(1.2f, 1.12f)
    ZudonStage.COSMIC -> Build(1f, 1f)
}

/** Draws the lifter of [stage] with his background, as in docs/levels/preview.html. [dp] = pixels per dp. */
internal fun drawLevel(canvas: Canvas, width: Float, height: Float, dp: Float, stage: ZudonStage, colors: MangaColors) {
    val brush = LevelBrush(canvas, width, height)
    val build = buildOf(stage)
    when (stage) {
        ZudonStage.HUMAN -> brush.human(build, colors, dp)
        ZudonStage.PEAK_HUMAN -> brush.peakHuman(build, colors)
        ZudonStage.ENHANCED_HUMAN -> brush.enhancedHuman(build, colors, dp)
        ZudonStage.SUPERHUMAN -> brush.superhuman(build)
        ZudonStage.TITAN -> brush.titan(build)
        ZudonStage.MYTHIC -> brush.mythic(build)
        ZudonStage.PLANETARY -> brush.planetary(build)
        ZudonStage.COSMIC -> brush.cosmic()
    }
}

/** A level that isn't reached yet: the outline of its body on black, with a little colour. */
internal fun drawComingLevel(canvas: Canvas, width: Float, height: Float, stage: ZudonStage) = with(LevelBrush(canvas, width, height)) {
    paper(LevelColors.ComingPaper)
    wedges(
        when (stage) {
            ZudonStage.HUMAN, ZudonStage.PEAK_HUMAN, ZudonStage.ENHANCED_HUMAN, ZudonStage.SUPERHUMAN -> LevelColors.ComingGrey
            ZudonStage.TITAN -> LevelColors.ComingTitan
            ZudonStage.MYTHIC -> LevelColors.ComingMythic
            ZudonStage.PLANETARY -> LevelColors.ComingPlanetary
            ZudonStage.COSMIC -> LevelColors.ComingCosmic
        }
    )
    lifter(
        buildOf(stage), Iron(LevelColors.ComingPaper, LevelColors.ComingLine, grow = 1.6f, plates = (stage.ordinal + 1).coerceAtMost(3)),
        listOf(Outline(LevelColors.ComingLine, 1.8f))
    ) { wholeBody(LevelColors.ComingPaper) }
}

/** Pencil: thin, pale, with the help lines of a sketch. */
private fun LevelBrush.human(build: Build, colors: MangaColors, dp: Float) {
    paper(colors.panel)
    val help = lineOf(colors.muted, dp)
    canvas.drawLine(0f, height / 2, width, height / 2, help)
    canvas.drawLine(width / 2, 0f, width / 2, height, help)
    canvas.drawCircle(width / 2, height / 2, height * 0.24f, help)
    lifter(build, Iron(colors.panel, colors.muted, grow = 1.6f, plates = 1), listOf(Outline(colors.muted, 1.8f))) {
        wholeBody(colors.panel)
        val hatching = Path()
        for (index in -60 until 60) {
            hatching.moveTo(index * 5f, 10f)
            hatching.lineTo(index * 5f + 130, -260f)
        }
        canvas.drawPath(hatching, lineOf(colors.muted.copy(alpha = 0.55f), 0.8f))
    }
}

/** Ink: fit, with abs and black shorts. */
private fun LevelBrush.peakHuman(build: Build, colors: MangaColors) {
    paper(colors.panel)
    lifter(
        build, Iron(colors.ink, colors.panel, grow = 0.8f, plates = 2), listOf(Outline(colors.ink, 3.4f)),
        onTop = { muscles(colors.ink, torso = 0.86f, lineWidth = 1.6f) }
    ) {
        wholeBody(colors.panel)
        canvas.drawRect(-90f, -88f, 90f, -48f, fillOf(colors.ink))
    }
}

/** Solid black and bigger, with the lines of his muscles and dots behind him. */
private fun LevelBrush.enhancedHuman(build: Build, colors: MangaColors, dp: Float) {
    paper(colors.panel)
    val size = max(0.8f * dp, unit)
    halftone(colors.ink, 8 * size, 1.4f * size)
    lifter(
        build, Iron(colors.ink, colors.panel, grow = 1.4f), listOf(Outline(colors.panel, 4f)),
        onTop = { muscles(colors.panel, torso = 1f, lineWidth = 2.3f) }
    ) {
        wholeBody(colors.ink)
        val legs = Path()
        for (side in SIDES) {
            legs.moveTo(side * 15, -76f)
            legs.quadTo(side * 27, -62f, side * 22, -48f)
            legs.moveTo(side * 24, -34f)
            legs.lineTo(side * 26, -18f)
        }
        canvas.drawPath(legs, lineOf(colors.panel, 2f, Paint.Cap.ROUND))
    }
}

private class Bolt(val x: Float, val y: Float, val angle: Float, val length: Float, val steps: Int)

private val BODY_BOLTS = listOf(
    Bolt(0f, -150f, 1.57f, 58f, 5), Bolt(13f, -84f, 1.35f, 76f, 6), Bolt(-13f, -84f, 1.79f, 76f, 6),
    Bolt(32f, -140f, -1.2f, 62f, 5), Bolt(-32f, -140f, -1.94f, 62f, 5)
)
private val AIR_BOLTS = listOf(
    Bolt(-108f, -120f, 1.2f, 62f, 4), Bolt(106f, -130f, 1.9f, 66f, 4), Bolt(-100f, -60f, 0.9f, 40f, 4), Bolt(104f, -52f, 2.2f, 38f, 4)
)

/** Blue energy with lightning in and around him, and a red cape. */
private fun LevelBrush.superhuman(build: Build) {
    paper(LevelColors.Yellow)
    wedges(LevelColors.Line)
    onHero {
        val cape = polygon(
            -30f to -150f, 30f to -150f, 52f to -96f, 74f to -44f, 96f to -8f, 70f to -14f, 58f to 2f, 36f to -10f, 16f to 3f, -4f to -9f,
            -26f to 2f, -44f to -12f, -66f to -2f, -84f to -22f, -62f to -60f, -48f to -100f
        )
        canvas.drawPath(cape, lineOf(LevelColors.Line, 5f, join = Paint.Join.ROUND))
        canvas.drawPath(cape, fillOf(LevelColors.Cape))
        val fold = lineOf(LevelColors.CapeFold, 3f)
        listOf(36f to 66f, 44f to 86f, -38f to -60f, -44f to -76f).forEach { (top, bottom) -> canvas.drawLine(top, -100f, bottom, -14f, fold) }
    }
    lifter(
        build, Iron(LevelColors.Line, LevelColors.White), listOf(Outline(LevelColors.Line, 6f), Outline(LevelColors.White, 3.2f)),
        onTop = { eyes(LevelColors.PaleYellow) }
    ) {
        wholeBody(LevelColors.Energy)
        bodyDots(LevelColors.EnergyDots, step = 6, shift = { 3f }, radius = { _, _ -> 1.5f })
        for ((color, lineWidth) in listOf(LevelColors.Line to 6f, LevelColors.PaleYellow to 3f)) {
            val paint = lineOf(color, lineWidth, Paint.Cap.ROUND)
            BODY_BOLTS.forEach { zigzag(it.x, it.y, it.angle, it.length, it.steps, paint) }
        }
    }
    onHero {
        AIR_BOLTS.forEach {
            zigzag(it.x, it.y, it.angle, it.length, it.steps, lineOf(LevelColors.Line, 8f))
            zigzag(it.x, it.y, it.angle, it.length, it.steps, lineOf(LevelColors.White, 3.6f))
        }
    }
}

private class Spike(val x: Float, val y: Float, val angle: Float, val height: Float)

private val SHOULDER_SPIKES = listOf(Spike(40f, -150f, 0.5f, 24f), Spike(28f, -156f, 0.15f, 18f), Spike(50f, -138f, 0.95f, 20f))

/** Stone, by far the widest, with fire in the cracks. */
private fun LevelBrush.titan(build: Build) {
    val random = SeededRandom(25)
    paper(LevelColors.TitanRed)
    wedges(LevelColors.Line, count = 60)
    onHero {
        for (side in SIDES) SHOULDER_SPIKES.forEach { spike ->
            canvas.save()
            canvas.translate(side * spike.x, spike.y)
            rotate(side * spike.angle)
            val shape = polygon(-8f to 8f, -4f to -spike.height * 0.7f, 2f to -spike.height, 9f to 8f)
            canvas.drawPath(shape, lineOf(LevelColors.Line, 4f, join = Paint.Join.ROUND))
            canvas.drawPath(shape, fillOf(LevelColors.Spike))
            canvas.restore()
        }
    }
    lifter(
        build, Iron(LevelColors.Line, LevelColors.White), listOf(Outline(LevelColors.White, 6.4f), Outline(LevelColors.Line, 4f)),
        onTop = { eyes(LevelColors.Yellow) }
    ) {
        wholeBody(LevelColors.Rock)
        repeat(150) { index ->
            val x = -110 + random.next() * 220
            val y = -215 + random.next() * 220
            val size = 8 + random.next() * 10
            val corners = Array(5) { corner ->
                val angle = corner * 1.257f + random.next() * 0.6f
                x + cos(angle) * size to y + sin(angle) * size
            }
            canvas.drawPath(polygon(*corners), fillOf(LevelColors.RockPieces[index % LevelColors.RockPieces.size]))
        }
        // The same cracks three times: black, fire, and the hot middle.
        for ((color, lineWidth) in listOf(LevelColors.Line to 7f, LevelColors.Fire to 4f, LevelColors.Yellow to 1.6f)) {
            val crack = SeededRandom(9)
            val paint = lineOf(color, lineWidth, Paint.Cap.ROUND, Paint.Join.ROUND)
            repeat(13) {
                val x = -75 + crack.next() * 150
                val y = -160 + crack.next() * 140
                val angle = crack.next() * 6.28f
                zigzag(x, y, angle, length = 34 + crack.next() * 26, steps = 4, paint)
            }
        }
    }
}

private class Shine(val x: Float, val y: Float, val radiusX: Float, val radiusY: Float)

private val GOLD_SHINE = listOf(
    Shine(-24f, -134f, 9f, 5f), Shine(-16f, -70f, 5f, 14f), Shine(-26f, -28f, 3.5f, 14f), Shine(-42f, -170f, 4f, 16f), Shine(-5f, -181f, 3.5f, 5f)
)

/** Gold, with a crown, a ring and rays. */
private fun LevelBrush.mythic(build: Build) {
    paper(LevelColors.Jade)
    halftone(LevelColors.JadeDots, 9 * unit, 1.9f * unit)
    val x = width / 2
    val y = height * 0.35f
    repeat(28) { index ->
        val angle = index * PI.toFloat() / 14
        val length = height * if (index % 2 == 1) 0.62f else 0.95f
        fun at(direction: Float, reach: Float) = x + cos(direction) * reach to y + sin(direction) * reach
        canvas.drawPath(
            polygon(at(angle - 0.045f, height * 0.2f), at(angle, length), at(angle + 0.045f, height * 0.2f)), fillOf(LevelColors.Yellow)
        )
    }
    canvas.drawCircle(x, y, height * 0.27f, lineOf(LevelColors.Line, 15 * unit))
    canvas.drawCircle(x, y, height * 0.27f, lineOf(LevelColors.Cream, 9 * unit))
    canvas.drawCircle(x, y, height * 0.2f, lineOf(LevelColors.Line, 9 * unit))
    canvas.drawCircle(x, y, height * 0.2f, lineOf(LevelColors.Yellow, 4 * unit))
    lifter(
        build, Iron(LevelColors.Line, LevelColors.Cream), listOf(Outline(LevelColors.White, 6.4f), Outline(LevelColors.Line, 4f)),
        onTop = {
            muscles(LevelColors.GoldLine, torso = 1.1f, lineWidth = 2.4f)
            eyes(LevelColors.White)
            val crown = polygon(-13f to -181f, -17f to -197f, -8f to -190f, 0f to -203f, 8f to -190f, 17f to -197f, 13f to -181f)
            canvas.drawPath(crown, lineOf(LevelColors.Line, 5f, join = Paint.Join.ROUND))
            canvas.drawPath(crown, fillOf(LevelColors.Cream))
        }
    ) {
        wholeBody(LevelColors.Gold)
        bodyDots(LevelColors.GoldDots, step = 5, shift = { row -> if (row % 2 == 1) 2.5f else 0f }) { dotX, dotY ->
            // Shade on his right side.
            if (dotX <= 0) 0.6f else if (abs(dotX) > 30 || dotY > -90) 2f else 1.1f
        }
        GOLD_SHINE.forEach {
            canvas.save()
            rotate(0.2f, it.x, it.y)
            oval(it.x, it.y, it.radiusX, it.radiusY, LevelColors.GoldShine)
            canvas.restore()
        }
    }
}

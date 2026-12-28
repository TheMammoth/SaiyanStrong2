package com.zudon.app.presentation.components

import android.graphics.Canvas
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.presentation.components.LevelBrush.Companion.polygon
import com.zudon.app.presentation.theme.LevelColors
import com.zudon.app.presentation.theme.MangaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Draws what is behind the lifter of [stage], as in docs/new_levels/preview.html. [dp] = pixels per dp. */
internal fun drawLevelBackground(canvas: Canvas, width: Float, height: Float, dp: Float, stage: ZudonStage, colors: MangaColors) {
    val brush = LevelBrush(canvas, width, height)
    when (stage) {
        ZudonStage.HUMAN -> brush.human(colors, dp)
        ZudonStage.PEAK_HUMAN -> brush.paper(colors.panel)
        ZudonStage.ENHANCED_HUMAN -> brush.enhancedHuman(colors, dp)
        ZudonStage.SUPERHUMAN -> brush.superhuman()
        ZudonStage.TITAN -> brush.titan()
        ZudonStage.MYTHIC -> brush.mythic()
        ZudonStage.PLANETARY -> brush.planetary()
        ZudonStage.COSMIC -> brush.cosmic()
    }
}

/** The help lines of a sketch. */
private fun LevelBrush.human(colors: MangaColors, dp: Float) {
    paper(colors.panel)
    val help = lineOf(colors.muted, dp)
    canvas.drawLine(0f, height / 2, width, height / 2, help)
    canvas.drawLine(width / 2, 0f, width / 2, height, help)
    canvas.drawCircle(width / 2, height / 2, height * 0.24f, help)
}

private fun LevelBrush.enhancedHuman(colors: MangaColors, dp: Float) {
    paper(colors.panel)
    val size = max(0.8f * dp, unit)
    halftone(colors.ink, 8 * size, 1.4f * size)
}

private fun LevelBrush.superhuman() {
    paper(LevelColors.Yellow)
    wedges(LevelColors.Line)
}

private fun LevelBrush.titan() {
    paper(LevelColors.TitanRed)
    wedges(LevelColors.Line, count = 60)
}

/** A ring and rays. */
private fun LevelBrush.mythic() {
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
}

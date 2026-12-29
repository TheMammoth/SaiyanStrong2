package com.zudon.app.presentation.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.PLATE_SOUND_START_S
import com.zudon.app.domain.util.RANK_END_S
import com.zudon.app.domain.util.RANK_HIT_S
import com.zudon.app.domain.util.RankHit
import com.zudon.app.domain.util.rankHitOf
import com.zudon.app.domain.util.rankNameShrink
import com.zudon.app.domain.util.rankPanelHeightDp
import com.zudon.app.presentation.theme.LevelColors
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.first

private val NameStyle = ZudonType.Heading.copy(fontSize = 21.sp, lineHeight = 28.sp)
private const val NAME_LINE_DP = 28f
private const val NAME_SIDE_DP = 14f
private const val NAME_ABOVE_DP = 7f
/** From how far away a plate comes. */
private const val PLATE_WAY_DP = 90f

/**
 * The panel of a new [rank], II or III: `rankPanel()` of docs/ranks/preview.html. Two plates fly onto the bar, and the name changes.
 * It starts once at least half of it is on the screen and [awaitTurn] returns, and stands still after that.
 *
 * [isPlayed] = the end picture at once, also when it's drawn anew later. [onStart] = it counts as played from here on. [onSound] =
 * now the sound has to start; safe to call again.
 */
@Composable
fun RankPanel(
    rank: Rank, isPlayed: Boolean, onStart: () -> Unit, onSound: () -> Unit, modifier: Modifier = Modifier, awaitTurn: suspend () -> Unit = {}
) {
    val isMoving = panelsMove()
    val seconds = remember(rank) { mutableFloatStateOf(if (isMoving && !isPlayed) 0f else RANK_END_S) }
    var isInSight by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val start by rememberUpdatedState(onStart)
    val sound by rememberUpdatedState(onSound)
    LaunchedEffect(rank) {
        if (isPlayed) return@LaunchedEffect sound()
        awaitTurn()
        snapshotFlow { isInSight }.first { it }
        lifecycle.currentStateFlow.first { it == Lifecycle.State.RESUMED }
        start()
        if (seconds.floatValue < RANK_END_S) {
            val begin = withFrameNanos { it }
            while (seconds.floatValue < RANK_END_S) {
                seconds.floatValue = minOf(RANK_END_S, (withFrameNanos { it } - begin) / 1_000_000_000f)
                if (seconds.floatValue >= PLATE_SOUND_START_S) sound()
            }
        }
        sound()
    }
    RankPanelPicture(
        rank, { seconds.floatValue },
        modifier.onGloballyPositioned { isInSight = it.size.height > 0 && it.boundsInWindow().height >= it.size.height / 2f }
    )
}

/** [seconds] since the start; read only while drawing. */
@Composable
private fun RankPanelPicture(rank: Rank, seconds: () -> Float, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val colors = LocalManga.current
    val assets = LocalContext.current.assets
    val measurer = rememberTextMeasurer()
    val extraName = NAME_LINE_DP * (LocalDensity.current.fontScale - 1)
    val height = rankPanelHeightDp(maxWidth.value, LocalConfiguration.current.screenHeightDp.toFloat(), extraName)
    Spacer(
        Modifier.fillMaxWidth().height(height.dp).cutBox("new rank", colors.panel, colors.ink, clip = true)
            .semantics { contentDescription = "New rank: ${rank.label}." }
            .drawWithCache {
                if (size.width < 1f || size.height < 1f) return@drawWithCache onDrawBehind {}
                val room = FrameRoom.toPx()
                val before = rank.stage.ranks[rank.number - 2]
                fun picture(of: Rank, layer: LevelLayer) = levelPicture(of, LevelView.BAR, layer, size, density, room, colors, assets)
                val ground = picture(rank.stage.ranks.first(), LevelLayer.GROUND)
                val oldMan = picture(before, LevelLayer.MAN)
                val newMan = picture(rank, LevelLayer.MAN)
                val hit = rankHitOf(rank.stage)
                val plates = flyingPlates(rank, size, room)
                val paint = PlatePaint.of(rank.stage, colors)
                val names = NameBoxes.of(before, rank, measurer, colors, size.width, room, density)
                val star = Path()
                onDrawBehind {
                    val now = seconds()
                    drawImage(ground)
                    translate(hit.shakeXDp(now).dp.toPx(), hit.dipYDp(now).dp.toPx()) { drawImage(if (hit.isOn(now)) newMan else oldMan) }
                    plates.forEach { plate ->
                        hit.plateWay(now)?.let { drawPlate(plate, it, paint) }
                        hit.starAge(now)?.let { drawStar(plate, it, hit, rank.stage.ordinal + plate.side, paint, star) }
                    }
                    with(names) { draw(hit, now, room) }
                }
            }
    )
}

/** Where a new plate ends, in px; [side] -1 = left, 1 = right. */
private class FlyingPlate(val side: Int, val x: Float, val y: Float, val halfWidth: Float, val halfHeight: Float)

private fun flyingPlates(rank: Rank, size: Size, room: Float): List<FlyingPlate> {
    val plate = plateOf(rank) ?: return emptyList()
    val place = LevelView.BAR.place(size.width, size.height, room)
    val unit = place.unit
    return listOf(-1, 1).map { side ->
        FlyingPlate(side, place.x(side * plate.x), place.y(plate.y), plate.halfWidth * unit, plate.halfHeight * unit)
    }
}

/** [body] and [edge] of a plate; [lines] = the speed lines and the star, [outline] = the line around the star. */
private class PlatePaint(val body: Color, val edge: Color, val lines: Color, val outline: Color) {
    companion object {
        fun of(stage: ZudonStage, colors: MangaColors) = when {
            stage == ZudonStage.HUMAN ->
                PlatePaint(if (colors.isNight) LevelColors.PencilPlateNight else LevelColors.PencilPlateDay, colors.muted, colors.ink, colors.panel)
            stage.hasTwoEditions -> PlatePaint(colors.ink, colors.panel, colors.ink, colors.panel)
            else -> PlatePaint(LevelColors.Line, LevelColors.White, LevelColors.White, LevelColors.Line)
        }
    }
}

/** [way] = what is left of its way, 1 to 0. */
private fun DrawScope.drawPlate(plate: FlyingPlate, way: Float, paint: PlatePaint) {
    val x = plate.x + plate.side * way * PLATE_WAY_DP.dp.toPx()
    for (line in -1..1) {
        val y = plate.y + line * plate.halfHeight * 0.6f
        val end = if (line == 0) 36.dp else 22.dp
        drawLine(
            paint.lines, Offset(x + plate.side * (plate.halfWidth + 5.dp.toPx()), y), Offset(x + plate.side * (plate.halfWidth + end.toPx()), y), 2.dp.toPx()
        )
    }
    fun box(color: Color, more: Float, radius: Float) = drawRoundRect(
        color, Offset(x - plate.halfWidth - more, plate.y - plate.halfHeight - more),
        Size(2 * (plate.halfWidth + more), 2 * (plate.halfHeight + more)), CornerRadius(radius)
    )
    box(paint.edge, 2.dp.toPx(), 5.dp.toPx())
    box(paint.body, 0f, 3.5.dp.toPx())
}

/** [age] 0 to 1. [path] is used again for every frame. */
private fun DrawScope.drawStar(plate: FlyingPlate, age: Float, hit: RankHit, turn: Int, paint: PlatePaint, path: Path) {
    val radius = (20 + hit.starPoints * 2.2f) * (0.5f + 0.6f * age) * density
    val x = plate.x + plate.side * plate.halfWidth
    path.rewind()
    repeat(2 * hit.starPoints) { index ->
        val angle = turn + index * PI.toFloat() / hit.starPoints
        val length = if (index % 2 == 1) radius * 0.42f else radius
        if (index == 0) path.moveTo(x + cos(angle) * length, plate.y + sin(angle) * length)
        else path.lineTo(x + cos(angle) * length, plate.y + sin(angle) * length)
    }
    path.close()
    val alpha = 1 - age * age
    drawPath(path, paint.lines, alpha)
    drawPath(path, paint.outline, alpha, Stroke(2.5.dp.toPx()))
}

/** The box with the name, before and after the hit. It grows from its bottom left corner. */
private class NameBoxes(private val before: NameBox, private val after: NameBox) {
    class NameBox(val text: TextLayoutResult, val line: Path, val fill: Path, val width: Float, val height: Float)

    private var lineColor = Color.Unspecified
    private var fillColor = Color.Unspecified

    fun DrawScope.draw(hit: RankHit, seconds: Float, room: Float) {
        val box = if (hit.isOn(seconds)) after else before
        translate(room, size.height - room - box.height) {
            scale(hit.nameScale(seconds), pivot = Offset(0f, box.height)) {
                drawPath(box.line, lineColor)
                drawPath(box.fill, fillColor)
                drawText(box.text, topLeft = Offset((box.width - box.text.size.width) / 2f, (box.height - box.text.size.height) / 2f))
            }
        }
    }

    companion object {
        fun of(before: Rank, rank: Rank, measurer: TextMeasurer, colors: MangaColors, panelWidth: Float, room: Float, density: Float): NameBoxes {
            val sides = 2 * NAME_SIDE_DP * density
            fun lay(of: Rank, numeral: Color, shrink: Float) = measurer.measure(
                buildAnnotatedString {
                    append(of.stage.label + " ")
                    withStyle(SpanStyle(color = numeral)) { append(of.numeral) }
                },
                NameStyle.copy(color = colors.ink, fontSize = NameStyle.fontSize * shrink, lineHeight = NameStyle.lineHeight * shrink),
                softWrap = false, maxLines = 1
            )
            // The new name is the longer one.
            val shrink = rankNameShrink(lay(rank, colors.ink, 1f).size.width.toFloat(), sides, panelWidth, room)
            fun box(text: TextLayoutResult): NameBox {
                val width = text.size.width + sides
                val height = text.size.height + 2 * NAME_ABOVE_DP * density
                val shape = cutBox(width, height, density, "new rank name", 3 * density)
                return NameBox(text, shape.outer.toPath(), shape.inner.toPath(), width, height)
            }
            return NameBoxes(box(lay(before, colors.ink, shrink)), box(lay(rank, colors.redText, shrink))).apply {
                lineColor = colors.ink
                fillColor = colors.panel
            }
        }
    }
}

@Composable
private fun RankPreview(stage: ZudonStage, seconds: Float = RANK_END_S) = ZudonTheme {
    Column { stage.ranks.drop(1).forEach { RankPanelPicture(it, { seconds }) } }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun EnhancedHumanRankPreview() = RankPreview(ZudonStage.ENHANCED_HUMAN)

@PreviewLightDark
@Composable
private fun HumanFlyingPreview() = RankPreview(ZudonStage.HUMAN, seconds = RANK_HIT_S - 0.05f)

@Preview(name = "Just after the hit")
@Preview(name = "On its side", widthDp = 740, heightDp = 340)
@Composable
private fun TitanHitPreview() = RankPreview(ZudonStage.TITAN, seconds = RANK_HIT_S + 0.05f)

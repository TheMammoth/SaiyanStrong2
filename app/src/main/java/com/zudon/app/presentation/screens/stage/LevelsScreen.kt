package com.zudon.app.presentation.screens.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.LevelProgress
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.LevelHistory
import com.zudon.app.domain.util.StageStep
import com.zudon.app.domain.util.nextStage
import com.zudon.app.domain.util.powerText
import com.zudon.app.domain.util.replayStep
import com.zudon.app.domain.util.spokenPower
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.LevelHero
import com.zudon.app.presentation.components.LevelView
import com.zudon.app.presentation.components.ProgressBar
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.previewPower
import com.zudon.app.presentation.theme.LevelColors
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// With the room for the frame.
private val PictureWidth = 140.dp
private val RowHeight = 132.dp
private val CurrentPictureHeight = 250.dp
private val LockSize = 24.sp

/** All eight levels under each other: the ones reached, the current one and the ones to come. */
@Composable
fun LevelsScreen(onBack: () -> Unit, onReplay: (StageStep) -> Unit, viewModel: LevelsViewModel = hiltViewModel()) {
    val progress by viewModel.uiState.collectAsStateWithLifecycle()
    LevelsPage(progress, onBack, viewModel::replayOf, onReplay)
}

/** [progress] null = still loading. */
@Composable
private fun LevelsPage(progress: LevelProgress?, onBack: () -> Unit, replayOf: (ZudonStage) -> StageStep?, onReplay: (StageStep) -> Unit) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader("Power", onBack = onBack)
        if (progress == null) return@Column
        val screen = LocalConfiguration.current
        val isWide = screen.screenWidthDp > screen.screenHeightDp
        val current = progress.power.stage
        // Item 0 is the text on top. Upright the level before stays in sight, so it's clear that there is more above.
        val firstShown = if (isWide) current.ordinal + 1 else current.ordinal
        LazyColumn(
            Modifier.fillMaxSize(),
            state = rememberLazyListState(if (current == ZudonStage.HUMAN) 0 else firstShown),
            contentPadding = PaddingValues(start = ZudonSpacing.Screen, end = ZudonSpacing.Screen, bottom = ZudonSpacing.Section),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    "Every set you log gives you power. More kg and more reps give more, and heavy sets of few reps count extra. " +
                        "With enough power he gets a new body.",
                    style = ZudonType.Body, color = colors.ink
                )
            }
            items(ZudonStage.entries, key = { it.name }) { stage ->
                val tap = replayOf(stage)?.let { step -> Modifier.clickable(onClickLabel = "Show this level", role = Role.Button) { onReplay(step) } } ?: Modifier
                if (stage == current) CurrentLevel(progress, isWide, tap)
                else LevelRow(stage, progress.reachedMs[stage].takeIf { stage < current }, isComing = stage > current, tap)
            }
        }
    }
}

/** A level that was reached at [reachedMs], or that [isComing]. [tap] = what a tap on the box does. */
@Composable
private fun LevelRow(stage: ZudonStage, reachedMs: Long?, isComing: Boolean, tap: Modifier) {
    val colors = LocalManga.current
    val detail = if (isComing) "From ${powerText(stage.threshold)} power" else reachedMs?.let { "Reached ${reachedDay(it)}" } ?: "Reached"
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).cutBox("level ${stage.name}", colors.panel, colors.ink, clip = true).then(tap)
            .clearAndSetSemantics { contentDescription = spokenPower("${stage.label}. $detail." + if (isComing) " Not reached yet." else "") },
        verticalAlignment = Alignment.CenterVertically
    ) {
        LevelHero(stage, Modifier.width(PictureWidth).heightIn(min = RowHeight).fillMaxHeight(), isFramed = true)
        Box(Modifier.width(3.dp).fillMaxHeight().background(colors.ink))
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FitText(stage.label, ZudonType.Title, colors.ink, maxLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isComing) Lock()
                Text(detail, style = ZudonType.Small, color = colors.muted)
            }
        }
    }
}

/** Not reached yet. The words for the screen reader are on the row. */
@Composable
private fun Lock() = Canvas(Modifier.size(with(LocalDensity.current) { LockSize.toDp() })) {
    drawRect(LevelColors.Line)
    // The drawing is 26 wide and high.
    scale(size.width / 26f, pivot = Offset.Zero) {
        val shackle = Path().apply {
            moveTo(9f, 12f)
            lineTo(9f, 9f)
            arcTo(Rect(9f, 5f, 17f, 13f), startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
            lineTo(17f, 12f)
        }
        drawPath(shackle, LevelColors.White, style = Stroke(2.4f))
        drawRect(LevelColors.White, Offset(6.5f, 12f), Size(13f, 8.5f))
    }
}

@Composable
private fun CurrentLevel(progress: LevelProgress, isWide: Boolean, tap: Modifier) {
    val colors = LocalManga.current
    val power = progress.power
    val next = nextStage(power.current)
    val left = next?.let { "${powerText(it.threshold - power.current)} to go" }
    val rest = next?.let {
        " to ${it.label}" + LevelHistory.timeLeft(it.threshold - power.current, progress.powerPerWeek)?.let { time -> ", $time" }.orEmpty()
    }
    val whole = if (next == null) "You are at the top." else "$left$rest"
    val box = Modifier.fillMaxWidth().cutBox("current level", colors.panel, colors.ink, clip = true).then(tap)
        .clearAndSetSemantics { contentDescription = spokenPower("${power.stage.label}. You are here. $whole") }
    val words = @Composable { modifier: Modifier ->
        Column(modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "You are here", style = ZudonType.Heading, color = colors.onInk,
                modifier = Modifier.cutBox("you are here", colors.ink, colors.ink).padding(horizontal = 10.dp, vertical = 4.dp)
            )
            FitText(power.stage.label, ZudonType.Display, colors.ink, maxLines = 2)
            if (next != null) ProgressBar(power.progressToNext, Modifier.fillMaxWidth())
            Text(
                buildAnnotatedString {
                    if (left == null) append(whole) else {
                        withStyle(SpanStyle(fontWeight = FontWeight.Black)) { append(left) }
                        append(rest)
                    }
                },
                style = ZudonType.Body, color = colors.ink
            )
        }
    }
    if (isWide) Row(box.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        LevelHero(power.stage, Modifier.weight(1f).heightIn(min = CurrentPictureHeight).fillMaxHeight(), LevelView.CLOSE, isFramed = true)
        Box(Modifier.width(3.dp).fillMaxHeight().background(colors.ink))
        words(Modifier.weight(1f))
    } else Column(box) {
        LevelHero(power.stage, Modifier.fillMaxWidth().height(CurrentPictureHeight), LevelView.CLOSE, isFramed = true)
        Box(Modifier.fillMaxWidth().height(3.dp).background(colors.ink))
        words(Modifier)
    }
}

/** "14 Sep", with the year when it isn't this year. */
private fun reachedDay(dateMs: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = dateMs }
    val isThisYear = day.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)
    return SimpleDateFormat(if (isThisYear) "d MMM" else "d MMM yyyy", Locale.US).format(Date(dateMs))
}

@Composable
private fun LevelsPreview(power: Int, powerPerWeek: Double?) = ZudonTheme {
    val level = previewPower(power)
    val reached = if (power == 0) emptyMap() else ZudonStage.entries.filter { it <= level.stage }.associateWith { 1_789_000_000_000 + it.ordinal * 1_000_000_000L }
    LevelsPage(LevelProgress(level, reached, powerPerWeek), onBack = {}, replayOf = ::replayStep, onReplay = {})
}

@ScreenPreviews
@Composable
private fun EnhancedHumanLevelsPreview() = LevelsPreview(162_000, 24_000.0)

@Preview(name = "No workouts yet")
@Composable
private fun FirstDayLevelsPreview() = LevelsPreview(0, null)

@Preview(name = "At the top", heightDp = 1800)
@Preview(name = "On its side", widthDp = 740, heightDp = 340)
@Composable
private fun CosmicLevelsPreview() = LevelsPreview(ZudonStage.COSMIC.threshold, 24_000.0)

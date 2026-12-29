package com.zudon.app.presentation.screens.stage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.LevelProgress
import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.powerText
import com.zudon.app.domain.util.spokenPower
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val BoxGap = 4.dp
/** "29 Dec" and "1 650 000" with normal text, and what the box around it takes. */
private const val DATE_DP = 45f
private const val LIMIT_DP = 68f
private const val BOX_SIDES_DP = 6f

/**
 * The boxes I, II and III of [stage]: filled with the day it was reached, dashed when it's still to come. [room] = the width there is
 * for all three; with big text they stand under each other. [onTap] gives null for a box that does nothing. Cosmic has none.
 */
@Composable
internal fun RankBoxes(stage: ZudonStage, progress: LevelProgress, room: Dp, onTap: (Rank) -> (() -> Unit)?) {
    if (stage.ranks.size == 1) return
    val current = progress.power.rank
    val hasLimits = stage == current.stage && current.number < stage.ranks.size
    val oneText = (if (hasLimits) LIMIT_DP else DATE_DP) * LocalDensity.current.fontScale + BOX_SIDES_DP
    val isStacked = room.value < oneText * stage.ranks.size + BoxGap.value * (stage.ranks.size - 1)
    val boxes = @Composable { modifier: Modifier ->
        stage.ranks.forEach { rank ->
            val isReached = rank <= current
            val day = if (isReached) progress.reachedMs[rank]?.let { reachedDay(it) } else null
            val detail = day ?: if (!isReached && hasLimits) powerText(rank.threshold) else null
            val words = if (isReached) day?.let { "Reached $it." } ?: "Reached." else "From ${powerText(rank.threshold)} power. Not reached yet."
            RankBox(rank, detail, isReached, isStacked, "${rank.label}. $words", onTap(rank), modifier)
        }
    }
    if (isStacked) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BoxGap)) { boxes(Modifier.fillMaxWidth()) }
    else Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BoxGap)) {
        boxes(Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun RankBox(rank: Rank, detail: String?, isReached: Boolean, isStacked: Boolean, words: String, onTap: (() -> Unit)?, modifier: Modifier) {
    val colors = LocalManga.current
    val color = if (isReached) colors.onInk else colors.muted
    val box = modifier.heightIn(min = 48.dp)
        .cutBox("rank ${rank.key}", if (isReached) colors.ink else colors.panel, if (isReached) colors.ink else colors.muted, 2.dp, dashed = !isReached, clip = true)
        .then(if (onTap != null) Modifier.clickable(onClickLabel = "Show this rank", role = Role.Button, onClick = onTap) else Modifier)
        .semantics(mergeDescendants = true) { contentDescription = spokenPower(words) }
    val texts = @Composable {
        Text(rank.numeral, style = ZudonType.Heading, color = color, modifier = Modifier.clearAndSetSemantics {})
        if (detail != null) Text(
            // A day with its year is too wide for a small box.
            detail.replace(YEAR_GAP, if (isStacked) " " else "\n"),
            style = ZudonType.Small, color = color, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics {}
        )
    }
    if (isStacked) Row(
        box.padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically
    ) { texts() }
    else Column(box.padding(vertical = 5.dp), Arrangement.Center, Alignment.CenterHorizontally) { texts() }
}

private const val YEAR_GAP = "  "

/** "14 Sep", with the year when it isn't this year. */
private fun reachedDay(dateMs: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = dateMs }
    val isThisYear = day.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)
    return SimpleDateFormat(if (isThisYear) "d MMM" else "d MMM${YEAR_GAP}yyyy", Locale.US).format(Date(dateMs))
}

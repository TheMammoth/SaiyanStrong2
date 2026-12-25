package com.saiyanstrong.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

/** The hero in all six drawing styles, with the power each one needs. [current] = the user's stage, if it should be marked. */
@Composable
fun StageDrawings(modifier: Modifier = Modifier, current: SaiyanStage? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SaiyanStage.entries.chunked(if (isVeryBigText()) 1 else 2).forEach { stages ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                stages.forEach { StageDrawing(it, isCurrent = it == current, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StageDrawing(stage: SaiyanStage, isCurrent: Boolean, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hero(HeroPose.PRESS, stage, Modifier.fillMaxWidth().height(120.dp).cutBox(stage.name, colors.panel, colors.ink, clip = true))
        Text(
            "${stage.ordinal + 1}. ${stage.label}" + if (isCurrent) " (you)" else "",
            style = SaiyanType.Heading, color = if (isCurrent) colors.onInk else colors.ink,
            modifier = if (isCurrent) Modifier.background(colors.ink).padding(horizontal = 6.dp) else Modifier
        )
        Text(
            if (stage.threshold == 0) "where everyone starts" else "from ${"%,d".format(stage.threshold)} power",
            style = SaiyanType.Small, color = colors.muted
        )
    }
}

@PreviewLightDark
@Composable
private fun StageDrawingsPreview() = SaiyanTheme {
    StageDrawings(Modifier.background(LocalManga.current.paper).padding(16.dp), current = SaiyanStage.SSJ1)
}

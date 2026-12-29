package com.zudon.app.presentation.components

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
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.powerText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** The eight bodies, small, with the power each one needs. */
@Composable
fun StageDrawings(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ZudonStage.entries.chunked(if (isVeryBigText()) 1 else 2).forEach { stages ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                stages.forEach { StageDrawing(it, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StageDrawing(stage: ZudonStage, modifier: Modifier) {
    val colors = LocalManga.current
    val limit = if (stage.threshold == 0) "where everyone starts" else "from ${powerText(stage.threshold)} power"
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LevelHero(stage.ranks.first(), Modifier.fillMaxWidth().height(124.dp).cutBox(stage.name, colors.panel, colors.ink, clip = true, inkRoom = InkRoom(vertical = 2.dp)), isFramed = true)
        FitText(stage.label, ZudonType.Heading, colors.ink, maxLines = 2)
        Text(limit, style = ZudonType.Small, color = colors.muted, modifier = Modifier.speaks(limit))
    }
}

@PreviewLightDark
@Composable
private fun StageDrawingsPreview() = ZudonTheme {
    StageDrawings(Modifier.background(LocalManga.current.paper).padding(16.dp))
}

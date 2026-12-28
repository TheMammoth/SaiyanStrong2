package com.zudon.app.presentation.screens.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.util.StageStep
import com.zudon.app.domain.util.powerText
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.HeroSoundWord
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.LevelHero
import com.zudon.app.presentation.components.LevelView
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.speaks
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.panelEnter
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** One page after the workout that reached a new level: the hero's body until now and the new one. */
@Composable
fun NewStageScreen(step: StageStep, onContinue: () -> Unit, onAllLevels: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalManga.current.paper).padding(ZudonSpacing.Screen)) {
        val isWide = maxWidth > maxHeight
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)) {
            if (isWide) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)) {
                    BeforePanel(step.from, Modifier.weight(3f).fillMaxHeight())
                    NewPanel(step.to, Modifier.weight(4f).fillMaxHeight())
                }
            } else {
                BeforePanel(step.from, Modifier.weight(3f).fillMaxWidth())
                NewPanel(step.to, Modifier.weight(4f).fillMaxWidth())
            }
            if (isWide) Row(horizontalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap), verticalAlignment = Alignment.CenterVertically) {
                SecondaryButton("All levels", onAllLevels, Modifier.weight(3f))
                MangaButton("Continue", onContinue, Modifier.weight(4f))
            } else {
                SecondaryButton("All levels", onAllLevels, Modifier.fillMaxWidth())
                MangaButton("Continue", onContinue, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun BeforePanel(stage: ZudonStage, modifier: Modifier) {
    val colors = LocalManga.current
    Box(modifier.panelEnter(0).cutBox("before", colors.panel, colors.ink, clip = true)) {
        LevelHero(stage, Modifier.fillMaxSize(), isFramed = true)
        Text(
            "Before", style = ZudonType.Body, color = colors.ink,
            modifier = Modifier.padding(12.dp).cutBox("before label", colors.panel, colors.ink).padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun NewPanel(stage: ZudonStage, modifier: Modifier) {
    val colors = LocalManga.current
    Box(modifier.panelEnter(4).cutBox("new stage", colors.panel, colors.ink, clip = true, ink = BoxInk.SPILLED, inkRoom = InkRoom.Spilled)) {
        LevelHero(stage, Modifier.fillMaxSize(), LevelView.CLOSE, isFramed = true)
        HeroSoundWord("バ\nン", stage, big = !isBigText(), Modifier.align(Alignment.TopEnd).padding(16.dp))
        Column(
            Modifier.align(Alignment.BottomStart).padding(14.dp).cutBox("new stage name", colors.panel, colors.ink)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text("New level", style = ZudonType.Body, color = colors.ink)
            FitText(stage.label.uppercase(), ZudonType.Display, colors.ink, maxLines = 2)
            val limit = "From ${powerText(stage.threshold)} power"
            Text(limit, style = ZudonType.Small, color = colors.ink, modifier = Modifier.speaks(limit))
        }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun EnhancedHumanPreview() = ZudonTheme { NewStageScreen(StageStep(ZudonStage.PEAK_HUMAN, ZudonStage.ENHANCED_HUMAN), {}, {}) }

@PreviewLightDark
@Composable
private fun CosmicPreview() = ZudonTheme { NewStageScreen(StageStep(ZudonStage.PLANETARY, ZudonStage.COSMIC), {}, {}) }

@Preview(name = "On its side", widthDp = 720, heightDp = 340)
@Composable
private fun SidewaysPreview() = ZudonTheme { NewStageScreen(StageStep(ZudonStage.SUPERHUMAN, ZudonStage.TITAN), {}, {}) }

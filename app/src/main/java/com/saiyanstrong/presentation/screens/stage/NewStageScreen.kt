package com.saiyanstrong.presentation.screens.stage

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
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.StageStep
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.Hero
import com.saiyanstrong.presentation.components.HeroSoundWord
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.components.panelEnter
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

/** One page after the workout that reached a new stage: the hero's drawing until now and the new one. */
@Composable
fun NewStageScreen(step: StageStep, onContinue: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().background(LocalManga.current.paper).padding(SaiyanSpacing.Screen)) {
        val isWide = maxWidth > maxHeight
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)) {
            if (isWide) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)) {
                    BeforePanel(step.from, Modifier.weight(3f).fillMaxHeight())
                    NewPanel(step.to, Modifier.weight(4f).fillMaxHeight())
                }
            } else {
                BeforePanel(step.from, Modifier.weight(3f).fillMaxWidth())
                NewPanel(step.to, Modifier.weight(4f).fillMaxWidth())
            }
            MangaButton("Continue", onContinue, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun BeforePanel(stage: SaiyanStage, modifier: Modifier) {
    val colors = LocalManga.current
    Box(modifier.panelEnter(0).cutBox("before", colors.panel, colors.ink, clip = true)) {
        Hero(HeroPose.PRESS, stage, Modifier.fillMaxSize())
        Text(
            "Before", style = SaiyanType.Body, color = colors.ink,
            modifier = Modifier.padding(12.dp).cutBox("before label", colors.panel, colors.ink).padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun NewPanel(stage: SaiyanStage, modifier: Modifier) {
    val colors = LocalManga.current
    Box(modifier.panelEnter(4).cutBox("new stage", colors.panel, colors.ink, clip = true)) {
        Hero(HeroPose.PRESS, stage, Modifier.fillMaxSize(), speedLines = true)
        HeroSoundWord("バ\nン", stage, big = !isBigText(), Modifier.align(Alignment.TopEnd).padding(16.dp))
        Column(
            Modifier.align(Alignment.BottomStart).padding(14.dp).cutBox("new stage name", colors.panel, colors.ink)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text("New drawing style", style = SaiyanType.Body, color = colors.ink)
            FitText(stage.label.uppercase(), SaiyanType.Display, colors.ink, maxLines = 2)
            Text("Power level ${"%,d".format(stage.threshold)}", style = SaiyanType.Small, color = colors.ink)
        }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun InkPreview() = SaiyanTheme { NewStageScreen(StageStep(SaiyanStage.BASE, SaiyanStage.SSJ1), onContinue = {}) }

@PreviewLightDark
@Composable
private fun FullColourPreview() = SaiyanTheme { NewStageScreen(StageStep(SaiyanStage.SSJ_GOD, SaiyanStage.ULTRA), onContinue = {}) }

@Preview(name = "On its side", widthDp = 720, heightDp = 340)
@Composable
private fun SidewaysPreview() = SaiyanTheme { NewStageScreen(StageStep(SaiyanStage.SSJ3, SaiyanStage.SSJ_GOD), onContinue = {}) }

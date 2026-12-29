package com.zudon.app.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.PowerLevel
import com.zudon.app.domain.model.ZudonStage
import com.zudon.app.domain.usecase.CalculatePowerLevelUseCase
import com.zudon.app.domain.util.HeroPose
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.Slant

/** What every screen has to survive: day, night, big text and a small phone. */
@Preview(name = "Day", heightDp = 1800)
@Preview(name = "Night", heightDp = 1800, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Big text", heightDp = 2400, fontScale = 1.5f)
@Preview(name = "Small phone", heightDp = 1800, widthDp = 320)
annotation class ScreenPreviews

/** For previews: so they stay right when the limits of the levels change. */
internal fun previewPower(power: Int): PowerLevel = CalculatePowerLevelUseCase().getPowerLevel(power)

@Composable
private fun PreviewPage(content: @Composable () -> Unit) = ZudonTheme {
    Column(
        Modifier.background(LocalManga.current.paper).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) { content() }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun ButtonsPreview() = PreviewPage {
    MangaButton("Start workout", {}, Modifier.fillMaxWidth())
    MangaButton("Can't be used yet", {}, Modifier.fillMaxWidth(), enabled = false)
    SecondaryButton("Edit", {})
    AddButton("Add set", {}, Modifier.fillMaxWidth())
    DeleteButton("Delete workout", {}, Modifier.fillMaxWidth())
    MangaIconButton(Icons.Default.Settings, "Settings", {})
    SegmentedChoice(listOf(1 to "Week", 2 to "Month", 3 to "All time"), 2, {})
    ArmorTextField("82.5", {}, "kg", Modifier.fillMaxWidth())
    Row { SetChip("+ RPE", false, "1", {}); SetChip("Competition", true, "2", {}, Modifier.padding(start = 6.dp)) }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Preview(name = "Big text, night", fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SwitchesPreview() = PreviewPage {
    MangaPanel("switches", slant = Slant.NONE) {
        SwitchRow("Moving panels", true, {}, hint = "Off when your phone reduces motion")
        SwitchRow("Sound words on screen", false, {})
        SwitchRow("On, can't be used now", true, {}, enabled = false)
        SwitchRow("Off, can't be used now", false, {}, enabled = false)
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun PanelsPreview() = PreviewPage {
    val ink = LocalManga.current.ink
    MangaPanel("a", halftone = true) {
        FitText("Close-grip bench press with a three second pause on the chest", ZudonType.Title, ink, maxLines = 5)
    }
    MangaPanel("b", slant = Slant.LEFT) { FitText("1,234,567.5 kg", ZudonType.BigNumber, ink) }
    MangaPanel("c", slant = Slant.NONE) { Text("No sets yet", style = ZudonType.Body, color = LocalManga.current.muted) }
    MangaPanel("d", slant = Slant.NONE) {
        ValueRow("Knee travel in the squat", "—")
        RowLine()
        ValueRow("Signed in as", "a.very.long.address@example.com", hint = "Last backup: never", onClick = {})
    }
    StatRow {
        StatTile("Volume", "1,234,567 kg", Modifier.weight(1f))
        StatTile("Speed-based one-rep max", "—", Modifier.weight(1f))
    }
}

@PreviewLightDark
@Composable
private fun ArtPreview() = PreviewPage {
    Burst { FitText("+2,450", ZudonType.Display, LocalManga.current.ink) }
    SpeechBubble("Your best squat in 8 weeks!")
    SoundWord("ドン", big = false)
    SoundWord("ドン", big = true)
    Box(Modifier.fillMaxWidth().height(80.dp)) { SpeedLines(Modifier.matchParentSize()) }
}

@PreviewLightDark
@Composable
private fun HeroStagesPreview() = PreviewPage {
    ZudonStage.entries.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { LevelHero(it.ranks.last(), Modifier.weight(1f).height(130.dp)) }
        }
    }
}

@PreviewLightDark
@Composable
private fun HeroPosesPreview() = PreviewPage {
    HeroPose.entries.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { ExercisePicture(LiftArt(null, it), Modifier.weight(1f).height(130.dp)) }
        }
    }
}

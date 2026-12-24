package com.saiyanstrong.presentation.screens.settings

import com.saiyanstrong.presentation.components.cutBox
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.AppLook
import com.saiyanstrong.domain.model.Appearance
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.presentation.components.Hero
import com.saiyanstrong.presentation.components.SwitchRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.MangaColors
import com.saiyanstrong.presentation.theme.MangaDay
import com.saiyanstrong.presentation.theme.MangaNight
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

/** Day, night or like the phone; moving panels; sound words. Changes the whole app at once. */
@Composable
internal fun LookSection(appearance: Appearance, onChange: (Appearance) -> Unit) {
    val colors = LocalManga.current
    SectionHeader("Look")
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppLook.entries.forEach { look ->
            LookTile(look, selected = look == appearance.look, onSelect = { onChange(appearance.copy(look = look)) }, Modifier.weight(1f))
        }
    }
    Column(Modifier.fillMaxWidth().cutBox("look switches", LocalManga.current.panel, LocalManga.current.ink)) {
        SwitchRow(
            "Moving panels", appearance.movingPanels, { onChange(appearance.copy(movingPanels = it)) },
            hint = "Off when your phone reduces motion"
        )
        HorizontalDivider(color = colors.ink, thickness = 2.dp)
        SwitchRow(
            "Sound words on screen", appearance.soundWords, { onChange(appearance.copy(soundWords = it)) },
            hint = "ドン when you log a set"
        )
    }
}

@Composable
private fun LookTile(look: AppLook, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val colors = LocalManga.current
    Column(
        modifier.fillMaxHeight().cutBox("look ${look.name}", if (selected) LocalManga.current.ink else LocalManga.current.panel, LocalManga.current.ink, clip = true)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(3.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp)) {
            when (look) {
                AppLook.DAY -> LookDrawing(MangaDay, Modifier.weight(1f))
                AppLook.NIGHT -> LookDrawing(MangaNight, Modifier.weight(1f))
                AppLook.PHONE -> {
                    LookDrawing(MangaDay, Modifier.weight(1f))
                    LookDrawing(MangaNight, Modifier.weight(1f))
                }
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(4.dp), contentAlignment = Alignment.Center) {
            Text(
                when (look) {
                    AppLook.DAY -> "Day"
                    AppLook.NIGHT -> "Night"
                    AppLook.PHONE -> "Like phone"
                },
                style = SaiyanType.Body, color = if (selected) colors.onInk else colors.ink, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LookDrawing(edition: MangaColors, modifier: Modifier) = CompositionLocalProvider(LocalManga provides edition) {
    Hero(HeroPose.PRESS, SaiyanStage.SSJ3, modifier.fillMaxHeight())
}

@PreviewLightDark
@Composable
private fun LookSectionPreview() {
    SaiyanTheme {
        Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LookSection(Appearance(), onChange = {})
        }
    }
}

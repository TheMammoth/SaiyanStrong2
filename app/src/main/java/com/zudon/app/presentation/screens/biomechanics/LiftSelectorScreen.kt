package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.LiftType
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

private val LIFTS = listOf(
    LiftType.SQUAT to "Squat", LiftType.DEADLIFT to "Deadlift", LiftType.OVERHEAD_PRESS to "Overhead press", LiftType.BENCH to "Bench press"
)

@Composable
fun LiftSelectorScreen(
    archetype: Archetype,
    chosen: LiftType,
    onBack: () -> Unit,
    onLiftChosen: (LiftType) -> Unit
) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader(title = "Pick a lift", onBack = onBack)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(ZudonSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)
        ) {
            Text(
                if (archetype == Archetype.ME) "With your own body" else "For the ${archetype.displayName()} build",
                style = ZudonType.Body, color = colors.ink
            )
            // The lift of the cards is the main button.
            LIFTS.forEach { (lift, name) ->
                if (lift == chosen) MangaButton(name, { onLiftChosen(lift) }, Modifier.fillMaxWidth(), seed = name)
                else SecondaryButton(name, { onLiftChosen(lift) }, Modifier.fillMaxWidth())
            }
        }
    }
}

@StickmanPreviews
@Composable
private fun LiftSelectorPreview() {
    ZudonTheme {
        LiftSelectorScreen(archetype = Archetype.LONG_FEMUR, chosen = LiftType.DEADLIFT, onBack = {}, onLiftChosen = {})
    }
}

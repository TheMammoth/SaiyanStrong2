package com.zudon.app.presentation.screens.biomechanics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.Archetype
import com.zudon.app.domain.model.ArchetypeInfo
import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.util.BodyMotion
import com.zudon.app.domain.util.RepTiming
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.MangaDialog
import com.zudon.app.presentation.components.RepClock
import com.zudon.app.presentation.components.SideManPicture
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.rememberRepClock
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

private const val CARD_RATIO = 1 / 1.08f
private val CARD_LIFTS = listOf(LiftType.SQUAT, LiftType.DEADLIFT)

@Composable
fun ArchetypeSelectionScreen(
    onBack: (() -> Unit)? = null,
    onArchetypeChosen: (Archetype, LiftType) -> Unit,
    onCompareAll: (LiftType) -> Unit,
    onOpenBodyMeasurements: () -> Unit,
    viewModel: ArchetypeSelectionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ArchetypeSelectionContent(
        uiState = uiState,
        onArchetypeClick = { archetype ->
            if (archetype == Archetype.ME && uiState.needsBodyProfile) {
                onOpenBodyMeasurements()
            } else {
                viewModel.onArchetypeSelected(archetype)
                onArchetypeChosen(archetype, uiState.lift)
            }
        },
        onCompareAll = { onCompareAll(uiState.lift) },
        onDisclaimerDismissed = viewModel::onDisclaimerDismissed,
        onLiftSelected = viewModel::onLiftSelected,
        onBack = onBack
    )
}

@Composable
fun ArchetypeSelectionContent(
    uiState: ArchetypeSelectionViewModel.UiState,
    onArchetypeClick: (Archetype) -> Unit,
    onCompareAll: () -> Unit,
    onDisclaimerDismissed: () -> Unit,
    onLiftSelected: (LiftType) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val colors = LocalManga.current
    val bigText = isBigText()
    // One clock for all: they lift at the same time. A long screenshot is taken in pieces, one after the other, so they wait
    // until it's done, or the last cards would be at a later moment.
    val clock = rememberRepClock(RepTiming.stillProgress(uiState.lift), runs = !LocalScrollCaptureInProgress.current)
    val viewCm = remember(uiState.motions) { viewOf(uiState.motions.values.toList()) }
    if (uiState.showDisclaimer) {
        MangaDialog(
            "About this tool", onDisclaimerDismissed,
            buttons = { SmallButton("Got it", onDisclaimerDismissed, Modifier.weight(1f), solid = true) }
        ) {
            Text(
                "This tool shows how body proportions affect movement mechanics. It is not " +
                    "medical or coaching advice. Consult a qualified coach for individual programming.",
                style = ZudonType.Body, color = colors.ink
            )
        }
    }

    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader(title = "Body mechanics", onBack = onBack)
        LazyVerticalGrid(
            // Two next to each other, more with the phone on its side. Big text: one per line.
            columns = GridCells.Adaptive(if (bigText) 280.dp else 150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(ZudonSpacing.Screen),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("How is your body built?", style = ZudonType.Title, color = colors.ink)
                    Text("Pick yourself or a body type. You can change this anytime.", style = ZudonType.Body, color = colors.muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CARD_LIFTS.forEach { lift ->
                            ZudonChip(lift.displayName(), lift == uiState.lift, { onLiftSelected(lift) }, Modifier.minimumInteractiveComponentSize())
                        }
                    }
                }
            }

            val me = ArchetypeInfo(
                Archetype.ME, "Me", if (uiState.needsBodyProfile) "Add your height to see yourself" else "Your own lengths"
            )
            items(listOf(me) + uiState.archetypes) { info ->
                ArchetypeCard(
                    info = info,
                    motion = uiState.motions[info.archetype],
                    clock = clock,
                    viewCm = viewCm,
                    selected = uiState.selectedArchetype == info.archetype,
                    sideBySide = bigText,
                    onClick = { onArchetypeClick(info.archetype) }
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                SecondaryButton("Not sure? Compare all four", onCompareAll, Modifier.fillMaxWidth().padding(top = 6.dp))
            }
        }
    }
}

/** [sideBySide] = the text next to the man, for big letters. */
@Composable
private fun ArchetypeCard(
    info: ArchetypeInfo,
    motion: BodyMotion?,
    clock: RepClock,
    viewCm: Double,
    selected: Boolean,
    sideBySide: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalManga.current
    val box = Modifier
        .fillMaxWidth()
        .cutBox(info.name, colors.panel, if (selected) colors.redText else colors.ink, if (selected) 4.dp else 2.dp, inkRoom = InkRoom(10.dp, 10.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 12.dp)
    if (sideBySide) {
        Row(box, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CardMan(motion, clock, viewCm, Modifier.width(104.dp))
            CardText(info, motion?.leanText(), selected, Modifier.weight(1f))
        }
    } else {
        Column(box) {
            CardMan(motion, clock, viewCm, Modifier.fillMaxWidth())
            CardText(info, motion?.leanText(), selected, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
    }
}

@Composable
private fun CardMan(motion: BodyMotion?, clock: RepClock, viewCm: Double, modifier: Modifier) {
    val shape = modifier.aspectRatio(CARD_RATIO)
    if (motion != null) SideManPicture(motion, clock, shape, viewCm = viewCm) else Spacer(shape)
}

/** [lean] = how far the back leans at the bottom of the squat or the start of the deadlift. */
@Composable
private fun CardText(info: ArchetypeInfo, lean: AnnotatedString?, selected: Boolean, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(info.name, style = ZudonType.Heading, color = colors.ink, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Default.Check, contentDescription = "Chosen", tint = colors.redText, modifier = Modifier.size(24.dp))
        }
        Text(info.description, style = ZudonType.Small, color = colors.muted)
        lean?.let { Text(it, style = ZudonType.Heading, color = colors.ink) }
    }
}

@StickmanPreviews
@Composable
private fun ArchetypeSelectionPreview() {
    ZudonTheme {
        ArchetypeSelectionContent(
            uiState = ArchetypeSelectionViewModel.UiState(
                archetypes = listOf(
                    ArchetypeInfo(Archetype.LONG_FEMUR, "Long Femur", "Long thighs, shorter back"),
                    ArchetypeInfo(Archetype.SHORT_FEMUR, "Short Femur", "Short thighs, longer back"),
                    ArchetypeInfo(Archetype.PROPORTIONAL, "Proportional", "Balanced"),
                    ArchetypeInfo(Archetype.WIDE_HIP, "Wide Hip", "Wider stance, knees out")
                ),
                motions = Archetype.entries.associateWith { previewMotion },
                selectedArchetype = Archetype.LONG_FEMUR,
                isLoading = false
            ),
            onArchetypeClick = {},
            onCompareAll = {},
            onDisclaimerDismissed = {},
            onBack = {}
        )
    }
}

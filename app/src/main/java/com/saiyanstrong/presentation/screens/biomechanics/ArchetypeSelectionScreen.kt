package com.saiyanstrong.presentation.screens.biomechanics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.domain.model.ArchetypeInfo
import com.saiyanstrong.domain.model.NodePosition
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

@Composable
fun ArchetypeSelectionScreen(
    onBack: (() -> Unit)? = null,
    onArchetypeChosen: (Archetype) -> Unit,
    onCompareAll: () -> Unit,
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
                onArchetypeChosen(archetype)
            }
        },
        onCompareAll = onCompareAll,
        onDisclaimerDismissed = viewModel::onDisclaimerDismissed,
        onBack = onBack
    )
}

@Composable
fun ArchetypeSelectionContent(
    uiState: ArchetypeSelectionViewModel.UiState,
    onArchetypeClick: (Archetype) -> Unit,
    onCompareAll: () -> Unit,
    onDisclaimerDismissed: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val colors = LocalManga.current
    val bigText = isBigText()
    if (uiState.showDisclaimer) {
        MangaDialog(
            "About this tool", onDisclaimerDismissed,
            buttons = { SmallButton("Got it", onDisclaimerDismissed, Modifier.weight(1f), solid = true) }
        ) {
            Text(
                "This tool shows how body proportions affect movement mechanics. It is not " +
                    "medical or coaching advice. Consult a qualified coach for individual programming.",
                style = SaiyanType.Body, color = colors.ink
            )
        }
    }

    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader(title = "Body mechanics", onBack = onBack)
        LazyVerticalGrid(
            // Two next to each other, more with the phone on its side. Big text: one per line.
            columns = GridCells.Adaptive(if (bigText) 280.dp else 150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(SaiyanSpacing.Screen),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("How is your body built?", style = SaiyanType.Title, color = colors.ink)
                    Text("Pick yourself or a body type. You can change this anytime.", style = SaiyanType.Body, color = colors.muted)
                }
            }

            val me = ArchetypeInfo(
                Archetype.ME, "Me", if (uiState.needsBodyProfile) "Add your height to see yourself" else "Your own lengths and depth"
            )
            items(listOf(me) + uiState.archetypes) { info ->
                ArchetypeCard(
                    info = info,
                    standingNodes = uiState.standingNodes[info.archetype].orEmpty(),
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

/** [sideBySide] = the text next to the stickman, for big letters. */
@Composable
private fun ArchetypeCard(
    info: ArchetypeInfo,
    standingNodes: List<NodePosition>,
    selected: Boolean,
    sideBySide: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalManga.current
    val box = Modifier
        .fillMaxWidth()
        .cutBox(info.name, colors.panel, if (selected) colors.redText else colors.ink, if (selected) 4.dp else 2.dp)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(10.dp)
    if (sideBySide) {
        Row(box, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            StickmanCanvas(nodes = standingNodes, showBar = true, canTurn = false, modifier = Modifier.width(104.dp).aspectRatio(0.8f))
            CardText(info, selected, Modifier.weight(1f))
        }
    } else {
        Column(box) {
            StickmanCanvas(nodes = standingNodes, showBar = true, canTurn = false, modifier = Modifier.fillMaxWidth().aspectRatio(0.8f))
            CardText(info, selected, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
    }
}

@Composable
private fun CardText(info: ArchetypeInfo, selected: Boolean, modifier: Modifier) {
    val colors = LocalManga.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(info.name, style = SaiyanType.Heading, color = colors.ink, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Default.Check, contentDescription = "Chosen", tint = colors.redText, modifier = Modifier.size(24.dp))
        }
        Text(info.description, style = SaiyanType.Small, color = colors.muted)
    }
}

@StickmanPreviews
@Composable
private fun ArchetypeSelectionPreview() {
    SaiyanTheme {
        ArchetypeSelectionContent(
            uiState = ArchetypeSelectionViewModel.UiState(
                archetypes = listOf(
                    ArchetypeInfo(Archetype.LONG_FEMUR, "Long Femur", "Long legs, shorter torso"),
                    ArchetypeInfo(Archetype.SHORT_FEMUR, "Short Femur", "Compact legs, longer torso"),
                    ArchetypeInfo(Archetype.PROPORTIONAL, "Proportional", "Balanced proportions"),
                    ArchetypeInfo(Archetype.WIDE_HIP, "Wide Hip", "Wider hip relative to shoulders")
                ),
                standingNodes = Archetype.entries.associateWith { previewNodes },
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

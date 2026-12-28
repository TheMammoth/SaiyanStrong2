package com.zudon.app.presentation.screens.recaps

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.MilestoneDef
import com.zudon.app.domain.model.MilestoneStatus
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.domain.model.RecapPeriod
import com.zudon.app.domain.usecase.RecapSummary
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.ZudonChip
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.SegmentedChoice
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter

private val TABS = listOf(0 to "Weekly", 1 to "Monthly", 2 to "Milestones")

/** Weekly and monthly recaps (finished periods with sessions) and the milestone list. */
@Composable
fun RecapsScreen(
    onBack: () -> Unit,
    onOpenRecap: (RecapKind, Long) -> Unit,
    viewModel: RecapsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notificationsOn by viewModel.notificationsOn.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Android 13+: ask once for notification permission, so "recap ready" notifications can show.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(notificationsOn) {
        if (notificationsOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    RecapsContent(state, onBack, onOpenRecap)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecapsContent(state: RecapsUiState, onBack: () -> Unit, onOpenRecap: (RecapKind, Long) -> Unit, firstTab: Int = 0) {
    var tab by rememberSaveable { mutableIntStateOf(firstTab) }
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader(title = "Recaps", onBack = onBack)
        val tabs = Modifier.fillMaxWidth().padding(horizontal = ZudonSpacing.Screen, vertical = 4.dp)
        // "Milestones" doesn't fit in a third of a small screen.
        if (isBigText()) FlowRow(tabs, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TABS.forEach { (index, title) -> ZudonChip(title, tab == index, { tab = index }, Modifier.minimumInteractiveComponentSize()) }
        } else SegmentedChoice(TABS, tab, { tab = it }, tabs)
        when {
            state.loading -> Text("Loading…", style = ZudonType.Body, color = colors.ink, modifier = Modifier.padding(16.dp))
            tab == 2 -> MilestoneList(state)
            else -> {
                val list = if (tab == 0) state.weekly else state.monthly
                if (list.isEmpty()) {
                    Text(
                        if (tab == 0) "No weekly recap yet. A recap is ready each Monday for a week with sessions."
                        else "No monthly recap yet. A recap is ready on the 1st for a month with sessions.",
                        style = ZudonType.Body, color = colors.ink, modifier = Modifier.padding(16.dp)
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list, key = { it.period.startMs }) { s -> SummaryRow(s) { onOpenRecap(s.period.kind, s.period.startMs) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(summary: RecapSummary, onClick: () -> Unit) {
    val colors = LocalManga.current
    Row(
        Modifier.fillMaxWidth().cutBox(periodLabel(summary.period), colors.panel, colors.ink, clip = true, inkRoom = InkRoom.InList)
            .clickable(onClickLabel = "Open", role = Role.Button, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(periodLabel(summary.period), style = ZudonType.Heading, color = colors.ink)
            Text(
                "${summary.sessions} session" + (if (summary.sessions == 1) "" else "s") + ", " + WeightFormatter.formatVolume(summary.volumeKg),
                style = ZudonType.Small, color = colors.muted
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.ink)
    }
}

@Composable
private fun MilestoneList(state: RecapsUiState) {
    val colors = LocalManga.current
    val reached = remember(state.milestones) { state.milestones.count { it.firstReachedMs != null } }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Text("$reached of ${state.milestones.size} reached", style = ZudonType.Heading, color = colors.ink) }
        items(state.milestones, key = { it.def.id }) { m ->
            val done = m.firstReachedMs != null
            val color = if (done) colors.ink else colors.muted
            Row(
                Modifier.fillMaxWidth().cutBox(m.def.id, colors.panel, colors.ink, 2.dp, inkRoom = InkRoom(vertical = 6.dp)).padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (done) "★" else "☆", style = ZudonType.Heading, color = color, modifier = Modifier.padding(end = 10.dp))
                ValueRow(m.def.title, m.firstReachedMs?.let { shortDate(it) } ?: "locked", enabled = done)
            }
        }
    }
}

private val previewRecaps = RecapsUiState(
    weekly = listOf(RecapSummary(RecapPeriod(RecapKind.WEEK, 1_700_000_000_000, 1_700_600_000_000), 1, 8_450.0)),
    milestones = listOf(
        MilestoneStatus(MilestoneDef("a", "250 kg deadlift", "LIFT_WEIGHT"), 1_700_000_000_000),
        MilestoneStatus(MilestoneDef("b", "A first video analysis of a very heavy single", "FIRST_ANALYSIS"), null)
    ),
    loading = false
)

@ScreenPreviews
@Composable
private fun RecapsPreview() = ZudonTheme { RecapsContent(previewRecaps, {}, { _, _ -> }) }

@ScreenPreviews
@Composable
private fun MilestonesPreview() = ZudonTheme { RecapsContent(previewRecaps, {}, { _, _ -> }, firstTab = 2) }

@ScreenPreviews
@Composable
private fun NoRecapsPreview() = ZudonTheme { RecapsContent(RecapsUiState(loading = false), {}, { _, _ -> }) }

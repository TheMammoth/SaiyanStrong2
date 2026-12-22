package com.saiyanstrong.presentation.screens.recaps

import com.saiyanstrong.presentation.theme.ArmorShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.presentation.components.ScreenHeader
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorShapeSmall
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.TextHigh
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.domain.usecase.RecapSummary
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.util.WeightFormatter

private val TABS = listOf("WEEKLY", "MONTHLY", "MILESTONES")

/** Weekly and monthly recaps (finished periods with sessions) and the milestone list. */
@Composable
fun RecapsScreen(
    onBack: () -> Unit,
    onOpenRecap: (RecapKind, Long) -> Unit,
    viewModel: RecapsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notificationsOn by viewModel.notificationsOn.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current

    // Android 13+: ask once for notification permission, so "recap ready" notifications can show.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(notificationsOn) {
        if (notificationsOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Column(Modifier.fillMaxSize().background(MatteBlack).statusBarsPadding()) {
        ScreenHeader(title = "Recaps", onBack = onBack)
        val accent = LocalSaiyanAccent.current
        TabRow(
            selectedTabIndex = tab, containerColor = Void, contentColor = accent,
            divider = { androidx.compose.material3.HorizontalDivider(color = Hairline) }
        ) {
            TABS.forEachIndexed { i, title ->
                Tab(selected = tab == i, onClick = { tab = i }, text = {
                    Text(
                        title.lowercase().replaceFirstChar { it.uppercase() },
                        style = SaiyanType.Body.copy(fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal),
                        color = if (tab == i) accent else TextMuted
                    )
                })
            }
        }
        when {
            state.loading -> Text("Loading…", color = TextHigh, modifier = Modifier.padding(16.dp))
            tab == 2 -> MilestoneList(state)
            else -> {
                val list = if (tab == 0) state.weekly else state.monthly
                if (list.isEmpty()) {
                    Text(
                        if (tab == 0) "No weekly recap yet — a recap is ready each Monday for a week with sessions."
                        else "No monthly recap yet — a recap is ready on the 1st for a month with sessions.",
                        color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(16.dp)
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
    Row(
        Modifier.fillMaxWidth().clip(ArmorShape).background(Armor).border(1.dp, Hairline, ArmorShape).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(periodLabel(summary.period), color = TextHigh, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                "${summary.sessions} session" + (if (summary.sessions == 1) "" else "s") + " · " + WeightFormatter.formatVolume(summary.volumeKg),
                color = TextMuted, fontSize = 13.sp
            )
        }
        Text("Open >", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun MilestoneList(state: RecapsUiState) {
    val reached = remember(state.milestones) { state.milestones.count { it.firstReachedMs != null } }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { Text("$reached of ${state.milestones.size} reached", color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        items(state.milestones, key = { it.def.id }) { m ->
            val done = m.firstReachedMs != null
            Row(
                Modifier.fillMaxWidth().background(Armor, ArmorShapeSmall).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (done) "★" else "☆", color = if (done) PowerAmber else Color.Gray, fontSize = 16.sp, modifier = Modifier.padding(end = 10.dp))
                Text(m.def.title, color = if (done) TextHigh else TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(m.firstReachedMs?.let { shortDate(it) } ?: "locked", color = if (done) NeonGreen else Color.Gray, fontSize = 13.sp)
            }
        }
    }
}

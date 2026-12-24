package com.saiyanstrong.presentation.screens.coach

import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.MangaSheet
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.model.WorkoutTemplate
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.util.WeightFormatter
import java.text.DateFormat
import java.util.Date

@Composable
fun AthleteDetailScreen(
    onBack: () -> Unit,
    viewModel: AthleteDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val myTemplates by viewModel.myTemplates.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    if (uiState.showTemplatePicker) {
        TemplatePickerSheet(
            templates = myTemplates,
            onPick = viewModel::onPushTemplate,
            onDismiss = viewModel::onDismissTemplatePicker
        )
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(snackbarData = data, containerColor = SaiyanGray, contentColor = TextHigh, actionColor = NeonGreen)
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .background(MatteBlack)
                
                .padding(padding)
        ) {
            ScreenHeader(title = "Athlete history", onBack = onBack)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Read-only",
                    color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    if (uiState.isPushing) "Pushing…" else "Push template",
                    color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(enabled = !uiState.isPushing) { viewModel.onShowTemplatePicker() }
                )
            }

            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading history…", color = TextMuted, fontSize = 13.sp)
                }
                uiState.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(uiState.error!!, color = DangerRed, fontSize = 13.sp)
                }
                uiState.sessions.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No sessions logged yet.", color = TextMuted, fontSize = 13.sp)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.sessions) { session -> ReadOnlySessionCard(session) }
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TemplatePickerSheet(
    templates: List<WorkoutTemplate>,
    onPick: (WorkoutTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    MangaSheet("push a template", onDismiss) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                "Push a template", color = TextHigh, fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 12.dp)
            )
            if (templates.isEmpty()) {
                Text(
                    "You don't have any templates yet — save one from a finished workout first.",
                    color = TextMuted, fontSize = 13.sp
                )
            } else {
                templates.forEach { template ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(template) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(template.name, color = NeonGreen, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("${template.exerciseIds.size} exercises", color = TextMuted, fontSize = 13.sp)
                        }
                        Text("Push", color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadOnlySessionCard(session: WorkoutSession) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .cutBox("session ${session.id}", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
            .padding(14.dp)
    ) {
        Text(
            session.title.ifBlank { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(session.dateMs)) },
            color = TextHigh, fontSize = 14.sp, fontWeight = FontWeight.Bold
        )
        Text(
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(session.dateMs)),
            color = TextMuted, fontSize = 13.sp
        )
        session.exerciseLogs.forEach { log ->
            val bestSet = log.sets.maxByOrNull { it.weightKg }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${log.sets.size} × ${log.exercise.name}", color = TextHigh, fontSize = 13.sp)
                bestSet?.let {
                    Text(
                        "${WeightFormatter.format(it.weightKg)} × ${it.reps}",
                        color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Volume ${WeightFormatter.formatVolume(session.totalVolumeKg)}", color = TextMuted, fontSize = 13.sp)
            Text("+${session.powerEarned} power", color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

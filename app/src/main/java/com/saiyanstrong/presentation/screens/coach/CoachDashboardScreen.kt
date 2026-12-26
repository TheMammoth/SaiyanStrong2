package com.saiyanstrong.presentation.screens.coach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.AthleteSummary
import com.saiyanstrong.domain.model.PowerLevel
import com.saiyanstrong.domain.model.SaiyanStage
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.RowLine
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.WeightFormatter
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit

@Composable
fun CoachDashboardScreen(
    onBack: () -> Unit,
    onAthleteClick: (String) -> Unit,
    viewModel: CoachDashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CoachDashboardContent(uiState, onBack, onAthleteClick)
}

@Composable
private fun CoachDashboardContent(uiState: CoachDashboardUiState, onBack: () -> Unit, onAthleteClick: (String) -> Unit) {
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenHeader(title = "My athletes", onBack = onBack)

            when {
                uiState.isLoading -> CoachMessage("Loading athletes…")
                uiState.error != null -> CoachMessage(uiState.error, isError = true)
                uiState.athletes.isEmpty() -> CoachMessage("No athletes yet. Share your invite code from Coach Mode settings.")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(SaiyanSpacing.Screen),
                    verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)
                ) {
                    items(uiState.athletes) { athlete ->
                        AthleteSummaryCard(athlete) { onAthleteClick(athlete.athleteId) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AthleteSummaryCard(athlete: AthleteSummary, onClick: () -> Unit) {
    val colors = LocalManga.current
    MangaPanel("athlete ${athlete.athleteId}", line = if (athlete.isStale) colors.redText else colors.ink, onClick = onClick) {
        Text(athlete.displayName ?: athlete.email ?: "Athlete", style = SaiyanType.Heading, color = colors.ink)
        if (athlete.isStale) Text("! No recent session", style = SaiyanType.Body, color = colors.redText)
        Text(
            athlete.lastSessionDateMs?.let { "Last session ${daysAgoLabel(it)}" } ?: "No sessions logged yet",
            style = SaiyanType.Small, color = colors.muted
        )
        ValueRow("This week", WeightFormatter.formatVolume(athlete.weeklyVolumeKg))
        RowLine()
        ValueRow("Stage", athlete.powerLevel.stage.label)
    }
}

private fun daysAgoLabel(dateMs: Long): String {
    val days = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - dateMs)
    return when {
        days <= 0L -> "today"
        days == 1L -> "yesterday"
        days < 7L -> "$days days ago"
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(dateMs))
    }
}

@ScreenPreviews
@Composable
private fun CoachDashboardPreview() = SaiyanTheme {
    val power = PowerLevel(62_000, SaiyanStage.SSJ2, 120_000, 0.2f)
    CoachDashboardContent(
        CoachDashboardUiState(
            isLoading = false,
            athletes = listOf(
                AthleteSummary("1", "Alexandra Papadopoulou-Konstantinidou", null, System.currentTimeMillis(), 18_250.0, power, isStale = false),
                AthleteSummary("2", null, "a.very.long.address@example.com", 1_760_000_000_000, 0.0, power, isStale = true),
                AthleteSummary("3", null, null, null, 0.0, power, isStale = true)
            )
        ), {}, {}
    )
}

@ScreenPreviews
@Composable
private fun CoachDashboardErrorPreview() = SaiyanTheme {
    CoachDashboardContent(CoachDashboardUiState(isLoading = false, error = "Couldn't load athletes"), {}, {})
}

package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.ExerciseRom
import com.saiyanstrong.domain.util.ExerciseRanker
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.screens.body.formatCm
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.ScouterGreen
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

/** Every exercise with its range of motion and where the number comes from. Tap one to measure it. */
@Composable
fun RomListScreen(
    onBack: () -> Unit,
    onExerciseClick: (Int) -> Unit,
    viewModel: RomListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val nowMs = remember { System.currentTimeMillis() }
    val ranked = remember(uiState, query) {
        ExerciseRanker.rank(uiState.rows.values.map { it.exercise }, uiState.usage, query, nowMs)
            .mapNotNull { uiState.rows[it.exercise.id] }
    }
    val accent = LocalSaiyanAccent.current

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Range of motion", onBack = onBack)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search exercises", style = SaiyanType.Body, color = TextMuted) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextMuted) },
            singleLine = true,
            textStyle = SaiyanType.Body,
            shape = ChipShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent, unfocusedBorderColor = Hairline,
                focusedTextColor = TextHigh, unfocusedTextColor = TextHigh,
                focusedContainerColor = ArmorRaised, unfocusedContainerColor = ArmorRaised, cursorColor = accent
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = SaiyanSpacing.Screen, vertical = 8.dp)
        )
        Text(
            "Your recent lifts come first. ≈ means an estimate. Tap an exercise to measure it.",
            style = SaiyanType.Small, color = TextMuted,
            modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen, vertical = 4.dp)
        )
        if (ranked.isEmpty() && !uiState.isLoading) {
            Text(
                "No exercise found.", style = SaiyanType.Body, color = TextMuted,
                modifier = Modifier.padding(SaiyanSpacing.Screen)
            )
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(ranked, key = { it.exercise.id }) { row ->
                Column(Modifier.fillMaxWidth().clickable { onExerciseClick(row.exercise.id) }) {
                    Column(
                        Modifier.padding(horizontal = SaiyanSpacing.Screen, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RomLine(row.exercise.name, row.rom, isStyle = false)
                        row.styles.forEach { RomLine(it.name, it.rom, isStyle = true) }
                    }
                    HorizontalDivider(color = Hairline, modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen))
                }
            }
        }
    }
}

@Composable
private fun RomLine(name: String, rom: ExerciseRom, isStyle: Boolean) {
    val result = rom.result
    Row(
        Modifier.fillMaxWidth().padding(start = if (isStyle) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            name, style = if (isStyle) SaiyanType.Small else SaiyanType.Body, color = if (isStyle) TextMuted else TextHigh,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            when {
                result == null -> "—"
                result.estimated -> "≈ ${formatCm(result.romCm)} cm"
                else -> "${formatCm(result.romCm)} cm"
            },
            style = SaiyanType.Body, color = if (result?.estimated == false) ScouterGreen else TextMuted,
            modifier = Modifier.padding(end = 8.dp)
        )
        if (result != null) RomSourceBadge(rom)
    }
}

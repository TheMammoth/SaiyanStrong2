package com.saiyanstrong.presentation.screens.exercises

import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.presentation.components.rankedExerciseItems
import com.saiyanstrong.domain.util.ExerciseRanker
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SaiyanChip
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.presentation.theme.TextMuted

@Composable
fun ExerciseBrowserScreen(
    onExerciseClick: (Int) -> Unit = {},
    onOpenBody: () -> Unit = {},
    viewModel: ExerciseBrowserViewModel = hiltViewModel()
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val usage by viewModel.usage.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ExerciseCategory?>(null) }
    var alphabetical by remember { mutableStateOf(false) }
    val nowMs = remember { System.currentTimeMillis() }

    // Smart order: recently used → done before → popular lifts → A–Z. Search keeps that order
    // inside each match group (see ExerciseRanker).
    val ranked = remember(exercises, usage, searchQuery, selectedCategory, alphabetical) {
        ExerciseRanker.rank(
            exercises = exercises.filter { selectedCategory == null || it.category == selectedCategory },
            usage = usage, query = searchQuery, nowMs = nowMs, alphabetical = alphabetical
        )
    }
    val showSections = searchQuery.isBlank() && !alphabetical

    Scaffold(containerColor = Void) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScreenHeader(title = "Exercises")

            // ── Body mechanics (was its own tab) ──────────────────────
            ArmorCard(onClick = onOpenBody, modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Accessibility, contentDescription = null, tint = LocalSaiyanAccent.current, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Body mechanics", style = SaiyanType.Heading, color = TextHigh)
                        Text("See how your proportions change the squat, deadlift, press and bench.", style = SaiyanType.Small, color = TextMuted)
                    }
                }
            }

            // ── Search ────────────────────────────────────────────────
            val accent = LocalSaiyanAccent.current
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search exercises", style = SaiyanType.Body, color = TextMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextMuted) },
                singleLine = true,
                textStyle = SaiyanType.Body,
                shape = ChipShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Hairline,
                    focusedTextColor = TextHigh,
                    unfocusedTextColor = TextHigh,
                    focusedContainerColor = ArmorRaised,
                    unfocusedContainerColor = ArmorRaised,
                    cursorColor = accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SaiyanSpacing.Screen, vertical = 12.dp)
            )

            // ── Filter chips ──────────────────────────────────────────
            LazyRow(
                contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                item { SaiyanChip("A–Z", alphabetical, { alphabetical = !alphabetical }) }
                item { SaiyanChip("All", selectedCategory == null, { selectedCategory = null }) }
                items(ExerciseCategory.entries.toList()) { cat ->
                    SaiyanChip(cat.name.lowercase().replaceFirstChar { it.uppercase() }, selectedCategory == cat, {
                        selectedCategory = if (selectedCategory == cat) null else cat
                    })
                }
            }

            Text(
                if (ranked.size == 1) "1 exercise" else "${ranked.size} exercises",
                style = SaiyanType.Small, color = TextMuted,
                modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen, vertical = 4.dp)
            )

            // ── List ──────────────────────────────────────────────────
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                rankedExerciseItems(ranked, usage, nowMs, showSections) { exercise -> onExerciseClick(exercise.id) }
            }
        }
    }
}

package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseCategory

@Composable
fun ExercisePickerSheet(
    exercises: List<Exercise>,
    usageCounts: Map<Int, Int> = emptyMap(),
    onExerciseSelected: (Exercise) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ExerciseCategory?>(null) }
    var sortByUsage by remember { mutableStateOf(true) }

    val filtered = remember(exercises, searchQuery, selectedCategory, sortByUsage) {
        exercises
            .filter { ex ->
                (searchQuery.isBlank() || ex.name.contains(searchQuery.trim(), ignoreCase = true)) &&
                (selectedCategory == null || ex.category == selectedCategory)
            }
            .let { list ->
                if (sortByUsage)
                    list.sortedWith(compareByDescending<Exercise> { usageCounts[it.id] ?: 0 }.thenBy { it.name })
                else
                    list.sortedBy { it.name }
            }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Void)
                .systemBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                ScreenHeader(title = "Pick an exercise", onBack = onDismiss)

                // ── Search ────────────────────────────────────────────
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
                        .padding(horizontal = SaiyanSpacing.Screen, vertical = 8.dp)
                )

                // ── Filter chips ──────────────────────────────────────
                LazyRow(
                    contentPadding = PaddingValues(horizontal = SaiyanSpacing.Screen),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    item { SaiyanChip("Recent", sortByUsage, { sortByUsage = true }) }
                    item { SaiyanChip("A–Z", !sortByUsage, { sortByUsage = false }) }
                    item { SaiyanChip("All", selectedCategory == null, { selectedCategory = null }) }
                    items(ExerciseCategory.entries.toList()) { category ->
                        SaiyanChip(category.name.lowercase().replaceFirstChar { it.uppercase() }, selectedCategory == category, {
                            selectedCategory = if (selectedCategory == category) null else category
                        })
                    }
                }

                Text(
                    if (filtered.size == 1) "1 exercise" else "${filtered.size} exercises",
                    style = SaiyanType.Small, color = TextMuted,
                    modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen, vertical = 4.dp)
                )

                // ── Exercise list ─────────────────────────────────────
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filtered, key = { it.id }) { exercise ->
                        ExercisePickerRow(
                            exercise = exercise,
                            usageCount = usageCounts[exercise.id] ?: 0,
                            onSelected = { onExerciseSelected(exercise) }
                        )
                        HorizontalDivider(color = Hairline, modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExercisePickerRow(
    exercise: Exercise,
    usageCount: Int,
    onSelected: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelected() }
            .padding(horizontal = SaiyanSpacing.Screen, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(exercise.name, style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = TextHigh)
            Text(
                exercise.category.name.lowercase().replaceFirstChar { it.uppercase() } + ", " +
                    exercise.primaryMuscles.first().name.replace('_', ' ').lowercase(),
                style = SaiyanType.Small, color = TextMuted
            )
        }
        if (usageCount > 0) {
            Text(
                "${usageCount}×",
                style = SaiyanType.Small, color = TextMuted,
                modifier = Modifier.clip(ChipShape).background(ArmorRaised).padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

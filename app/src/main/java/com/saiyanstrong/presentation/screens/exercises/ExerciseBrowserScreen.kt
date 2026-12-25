package com.saiyanstrong.presentation.screens.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.ExerciseCategory
import com.saiyanstrong.domain.util.ExerciseRanker
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.presentation.components.LiftPicture
import com.saiyanstrong.presentation.components.MangaTextField
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.rankedExerciseItems
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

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

    Scaffold(containerColor = LocalManga.current.paper) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScreenHeader(title = "Exercises")

            // ── Search ────────────────────────────────────────────────
            MangaTextField(
                value = searchQuery, onValueChange = { searchQuery = it }, placeholder = "Search exercises",
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = LocalManga.current.muted) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = SaiyanSpacing.Screen, vertical = 12.dp)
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

            // ── List ──────────────────────────────────────────────────
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item(key = "body mechanics") { BodyMechanicsCard(onOpenBody) }
                item(key = "count") {
                    Text(
                        if (ranked.size == 1) "1 exercise" else "${ranked.size} exercises",
                        style = SaiyanType.Small, color = LocalManga.current.muted,
                        modifier = Modifier.padding(start = SaiyanSpacing.Screen, end = SaiyanSpacing.Screen, top = 12.dp, bottom = 4.dp)
                    )
                }
                rankedExerciseItems(ranked, usage, nowMs, showSections) { exercise -> onExerciseClick(exercise.id) }
            }
        }
    }
}

@Composable
private fun BodyMechanicsCard(onClick: () -> Unit) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = SaiyanSpacing.Screen).padding(top = 4.dp)
            .cutBox("body mechanics", colors.panel, colors.ink, clip = true).clickable(role = Role.Button, onClick = onClick)
    ) {
        LiftPicture(LiftArt(null, HeroPose.SQUAT), "body mechanics title") {
            Text("Body mechanics", style = SaiyanType.Title, color = colors.ink)
            Text("See how your proportions change the squat, deadlift, press and bench.", style = SaiyanType.Small, color = colors.ink)
        }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun BodyMechanicsPreview() = SaiyanTheme { BodyMechanicsCard {} }

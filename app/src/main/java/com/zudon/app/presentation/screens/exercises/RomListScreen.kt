package com.zudon.app.presentation.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zudon.app.domain.model.Exercise
import com.zudon.app.domain.model.ExerciseCategory
import com.zudon.app.domain.model.ExerciseMechanics
import com.zudon.app.domain.model.ExerciseRom
import com.zudon.app.domain.model.MuscleGroup
import com.zudon.app.domain.model.RomResult
import com.zudon.app.domain.model.RomSource
import com.zudon.app.domain.util.ExerciseRanker
import com.zudon.app.domain.util.artFor
import com.zudon.app.presentation.components.ExercisePicture
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.MangaTextField
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.screens.body.formatCm
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** Every exercise with its range of motion and where the number comes from. Tap one to measure it. */
@Composable
fun RomListScreen(
    onBack: () -> Unit,
    onExerciseClick: (Int) -> Unit,
    viewModel: RomListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RomListContent(uiState, onBack, onExerciseClick)
}

@Composable
private fun RomListContent(uiState: RomListUiState, onBack: () -> Unit, onExerciseClick: (Int) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val nowMs = remember { System.currentTimeMillis() }
    val ranked = remember(uiState, query) {
        ExerciseRanker.rank(uiState.rows.values.map { it.exercise }, uiState.usage, query, nowMs)
            .mapNotNull { uiState.rows[it.exercise.id] }
    }
    val colors = LocalManga.current

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Range of motion", onBack = onBack)
        MangaTextField(
            value = query, onValueChange = { query = it }, placeholder = "Search exercises",
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.muted) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = ZudonSpacing.Screen, vertical = 8.dp)
        )
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "explanation") {
                Text(
                    "Your recent lifts come first. ≈ means an estimate. Tap an exercise to measure it.",
                    style = ZudonType.Small, color = colors.muted, modifier = Modifier.padding(horizontal = ZudonSpacing.Screen, vertical = 4.dp)
                )
            }
            if (ranked.isEmpty() && !uiState.isLoading) item(key = "nothing") {
                Text("No exercise found.", style = ZudonType.Body, color = colors.ink, modifier = Modifier.padding(ZudonSpacing.Screen))
            }
            items(ranked, key = { it.exercise.id }) { row -> RomRow(row) { onExerciseClick(row.exercise.id) } }
        }
    }
}

/** The drawing, the exercise with its range of motion, and its styles under it. */
@Composable
private fun RomRow(row: RomListRow, onClick: () -> Unit) {
    val colors = LocalManga.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ZudonSpacing.Screen, vertical = 4.dp).height(IntrinsicSize.Min)
            .cutBox("range ${row.exercise.id}", colors.panel, colors.ink, clip = true, inkRoom = InkRoom.InList).clickable(role = Role.Button, onClick = onClick)
    ) {
        ExercisePicture(artFor(row.exercise), Modifier.width(64.dp).fillMaxHeight(), dark = true)
        Column(
            Modifier.weight(1f).heightIn(min = 64.dp).padding(start = 12.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
        ) {
            RomLine(row.exercise.name, row.rom, isStyle = false)
            row.styles.forEach { RomLine(it.name, it.rom, isStyle = true) }
        }
    }
}

/** With big text the number stands under the name. */
@Composable
private fun RomLine(name: String, rom: ExerciseRom, isStyle: Boolean) {
    val colors = LocalManga.current
    val result = rom.result
    val title = @Composable { modifier: Modifier ->
        Text(name, style = if (isStyle) ZudonType.Small else ZudonType.Heading, color = if (isStyle) colors.muted else colors.ink, modifier = modifier)
    }
    val number = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    result == null -> "—"
                    result.estimated -> "≈ ${formatCm(result.romCm)} cm"
                    else -> "${formatCm(result.romCm)} cm"
                },
                style = ZudonType.Body, color = if (result?.estimated == false) colors.ink else colors.muted, maxLines = 1
            )
            if (result != null) RomSourceBadge(rom)
        }
    }
    if (isBigText()) Column {
        title(Modifier)
        number()
    } else Row(verticalAlignment = Alignment.CenterVertically) {
        title(Modifier.weight(1f).padding(end = 8.dp))
        number()
    }
}

private fun previewRow(id: Int, name: String, result: RomResult?, styles: List<StyleRomRow> = emptyList()) = RomListRow(
    Exercise(id, name, ExerciseCategory.SQUAT, listOf(MuscleGroup.QUADRICEPS), emptyList(), "", ""), previewRom(result), styles
)

private fun previewRom(result: RomResult?) = ExerciseRom(ExerciseMechanics(1, "Squat"), result, tape = null, videoCount = 0)

@ScreenPreviews
@Composable
private fun RomListPreview() = ZudonTheme {
    val measured = RomResult(58.5, RomSource.VIDEO, estimated = false)
    val rows = listOf(
        previewRow(1, "Squat (Barbell)", measured, listOf(StyleRomRow(1, "Competition", previewRom(measured)))),
        previewRow(2, "Close-grip bench press with a three second pause", RomResult(41.0, RomSource.DEFAULT, estimated = true)),
        previewRow(3, "Dip", null)
    )
    Box(Modifier.background(LocalManga.current.paper)) {
        RomListContent(RomListUiState(isLoading = false, rows = rows.associateBy { it.exercise.id }), {}, {})
    }
}

package com.saiyanstrong.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.util.ExerciseRanker
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The ranked exercise list shared by the Exercises tab and the workout's exercise picker.
 * With [showSections] (empty search, smart order) each group gets a heading.
 */
fun LazyListScope.rankedExerciseItems(
    ranked: List<ExerciseRanker.Ranked>,
    usage: Map<Int, ExerciseUsage>,
    nowMs: Long,
    showSections: Boolean,
    onClick: (Exercise) -> Unit
) {
    if (!showSections) {
        items(ranked, key = { it.exercise.id }) { item ->
            ExerciseListRow(item.exercise, usage[item.exercise.id], nowMs) { onClick(item.exercise) }
        }
        return
    }
    ranked.groupBy { it.section }.toSortedMap().forEach { (section, group) ->
        item(key = "section_${section.name}") {
            Text(
                sectionTitle(section),
                style = SaiyanType.Small.copy(fontWeight = FontWeight.SemiBold),
                color = if (section == ExerciseRanker.Section.RECENT) LocalSaiyanAccent.current else TextMuted,
                modifier = Modifier.padding(start = SaiyanSpacing.Screen, end = SaiyanSpacing.Screen, top = 16.dp, bottom = 4.dp)
            )
        }
        items(group, key = { it.exercise.id }) { item ->
            ExerciseListRow(item.exercise, usage[item.exercise.id], nowMs) { onClick(item.exercise) }
        }
    }
}

@Composable
private fun ExerciseListRow(exercise: Exercise, usage: ExerciseUsage?, nowMs: Long, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = SaiyanSpacing.Screen, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = TextHigh)
                Text(
                    exercise.category.name.lowercase().replaceFirstChar { it.uppercase() } + ", " +
                        exercise.primaryMuscles.first().name.replace('_', ' ').lowercase(),
                    style = SaiyanType.Small, color = TextMuted
                )
            }
            if (usage != null && usage.count > 0) {
                Text(
                    "${usage.count}× · ${lastUsedLabel(usage.lastUsedMs, nowMs)}",
                    style = SaiyanType.Small, color = TextMuted,
                    modifier = Modifier.clip(ChipShape).background(ArmorRaised).padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        HorizontalDivider(color = Hairline, modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen))
    }
}

internal fun sectionTitle(section: ExerciseRanker.Section): String = when (section) {
    ExerciseRanker.Section.RECENT -> "Recently used"
    ExerciseRanker.Section.YOURS -> "Done before"
    ExerciseRanker.Section.POPULAR -> "Popular lifts"
    ExerciseRanker.Section.OTHER -> "All exercises"
}

/** "today", "yesterday", "3 days ago", "2 weeks ago", else "14 Dec". */
internal fun lastUsedLabel(lastUsedMs: Long, nowMs: Long): String {
    val days = ((nowMs - lastUsedMs) / 86_400_000L).coerceAtLeast(0)
    return when {
        days == 0L -> "today"
        days == 1L -> "yesterday"
        days < 14 -> "$days days ago"
        days < 60 -> "${days / 7} weeks ago"
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(lastUsedMs))
    }
}

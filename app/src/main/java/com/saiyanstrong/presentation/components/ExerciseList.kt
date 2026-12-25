package com.saiyanstrong.presentation.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseUsage
import com.saiyanstrong.domain.util.ExerciseRanker
import com.saiyanstrong.domain.util.artFor
import com.saiyanstrong.presentation.theme.SaiyanType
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
                sectionTitle(section), style = SaiyanType.Title, color = LocalManga.current.ink,
                modifier = Modifier.padding(start = SaiyanSpacing.Screen, end = SaiyanSpacing.Screen, top = 18.dp, bottom = 6.dp)
            )
        }
        items(group, key = { it.exercise.id }) { item ->
            ExerciseListRow(item.exercise, usage[item.exercise.id], nowMs) { onClick(item.exercise) }
        }
    }
}

/** Name, kind and muscles on the left, how often and when on the right; with big text under the name. */
@Composable
private fun ExerciseListRow(exercise: Exercise, usage: ExerciseUsage?, nowMs: Long, onClick: () -> Unit) {
    val colors = LocalManga.current
    val kind = exercise.category.name.lowercase().replaceFirstChar { it.uppercase() }
    val muscles = exercise.primaryMuscles.joinToString { it.name.replace('_', ' ').lowercase() }
    val used = usage?.takeIf { it.count > 0 }?.let { "${it.count}×" to lastUsedLabel(it.lastUsedMs, nowMs) }
    val bigText = isBigText()
    LiftRow(
        seed = "list ${exercise.id}", title = exercise.name,
        detail = "$kind, $muscles" + if (bigText && used != null) "\n${used.first}, ${used.second}" else "",
        onClick = onClick, detailLines = if (bigText) 5 else 3,
        modifier = Modifier.padding(horizontal = SaiyanSpacing.Screen, vertical = 4.dp),
        end = if (bigText || used == null) null else ({
            Column(Modifier.padding(end = 12.dp), horizontalAlignment = Alignment.End) {
                Text(used.first, style = SaiyanType.Heading, color = colors.ink, maxLines = 1)
                Text(used.second, style = SaiyanType.Small, color = colors.muted, maxLines = 1)
            }
        })
    ) { ExercisePicture(artFor(exercise), it, dark = true) }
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

package com.saiyanstrong.presentation.screens.workout

import androidx.compose.ui.graphics.Color
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.SoundWordFlash
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.Exercise
import com.saiyanstrong.domain.model.ExerciseLog
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.SetLog
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.domain.model.VideoAnalysisSummary
import com.saiyanstrong.domain.model.WorkResult
import com.saiyanstrong.domain.model.weightStepKg
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SupersetLabel
import com.saiyanstrong.presentation.components.supersetBar
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted

// ── Exercise log card ─────────────────────────────────────────────────────────

@Composable
internal fun ExerciseLogCard(
    exerciseLog: ExerciseLog,
    previousSets: List<SetLog> = emptyList(),
    pendingCount: Int = 0,
    /** The first pending rows, when the workout comes from a template with targets. */
    plannedSets: List<PlannedSet> = emptyList(),
    templateNote: String? = null,
    /** The user's own note on this exercise. */
    note: String? = null,
    isInSuperset: Boolean = false,
    /** null = not possible here, so the menu leaves it out. */
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onReplace: (() -> Unit)? = null,
    onLinkWithNext: (() -> Unit)? = null,
    onUnlink: (() -> Unit)? = null,
    onSaveNote: (String) -> Unit = {},
    restTimerSecondsRemaining: Int? = null,
    restTimerTotalSeconds: Int = 90,
    restLabel: String = "1:30",
    defaultRestSeconds: Int = 90,
    onAddSetClicked: () -> Unit = {},
    onLogSet: (Double, Int, Float?, Boolean, SetType, Int?) -> Unit = { _, _, _, _, _, _ -> },
    onRemovePendingSet: (Int?) -> Unit = {},
    onEditSet: (Int, Double, Int, Float?, Boolean) -> Unit = { _, _, _, _, _ -> },
    onDeleteSet: (Int) -> Unit = {},
    onSkipRest: () -> Unit = {},
    onAdjustRest: (Int) -> Unit = {},
    onRemoveExercise: () -> Unit = {},
    onSetRestTimer: (Int?) -> Unit = {},
    onRecordBarPath: () -> Unit = {},
    analysisSummaries: Map<Long, VideoAnalysisSummary> = emptyMap(),
    onOpenAnalysis: (Long) -> Unit = {},
    onSetType: (Int, SetType) -> Unit = { _, _ -> },
    workFor: (SetLog) -> WorkResult? = { null },
    styles: List<LiftStyle> = emptyList(),
    onSetStyle: (Int, Long?) -> Unit = { _, _ -> }
) {
    val lastWeight = exerciseLog.sets.lastOrNull()?.weightKg ?: 60.0
    val lastReps   = exerciseLog.sets.lastOrNull()?.reps ?: 5
    val stepKg = exerciseLog.exercise.weightStepKg

    var showMenu by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showRestDialog by remember { mutableStateOf(false) }
    // The set just logged here (its place in the list), for the sound word over its row.
    var justLoggedIndex by remember { mutableStateOf<Int?>(null) }

    val accent = LocalSaiyanAccent.current
    Column(
        Modifier.fillMaxWidth()
            .cutBox("exercise ${exerciseLog.exercise.id}", LocalManga.current.panel, LocalManga.current.ink)
            .supersetBar(isInSuperset)
    ) {
        // Exercise header
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (isInSuperset) SupersetLabel()
                Text(exerciseLog.exercise.name, style = SaiyanType.Heading, color = TextHigh)
                templateNote?.let { Text(it, style = SaiyanType.Small, color = TextHigh) }
                note?.let { Text(it, style = SaiyanType.Small, color = TextMuted) }
                lastTimeLine(previousSets)?.let {
                    Text(it, style = SaiyanType.Small, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Exercise options", tint = TextMuted)
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false },
            containerColor = Color.Transparent, shadowElevation = 0.dp,
            modifier = Modifier.cutBox("exercise menu", LocalManga.current.panel, LocalManga.current.ink)
        ) {
                    DropdownMenuItem(
                        text = { Text("Rest timer ($restLabel)", style = SaiyanType.Body) },
                        leadingIcon = { Icon(Icons.Default.Timer, null, tint = TextHigh, modifier = Modifier.size(20.dp)) },
                        onClick = { showMenu = false; showRestDialog = true }
                    )
                    if (exerciseLog.sets.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Record bar speed (set ${exerciseLog.sets.size})", style = SaiyanType.Body) },
                            leadingIcon = { Icon(Icons.Default.Videocam, null, tint = accent, modifier = Modifier.size(20.dp)) },
                            onClick = { showMenu = false; onRecordBarPath() }
                        )
                    }
                    val choose = { action: () -> Unit -> { showMenu = false; action() } }
                    MenuItem(if (note == null) "Add note" else "Edit note", Icons.AutoMirrored.Filled.Notes, choose { showNoteDialog = true })
                    onMoveUp?.let { MenuItem("Move up", Icons.Default.KeyboardArrowUp, choose(it)) }
                    onMoveDown?.let { MenuItem("Move down", Icons.Default.KeyboardArrowDown, choose(it)) }
                    onReplace?.let { MenuItem("Replace", Icons.Default.SwapHoriz, choose(it)) }
                    onLinkWithNext?.let { MenuItem("Superset with next", Icons.Default.Link, choose(it)) }
                    onUnlink?.let { MenuItem("Remove from superset", Icons.Default.LinkOff, choose(it)) }
                    DropdownMenuItem(
                        text = { Text("Remove exercise", style = SaiyanType.Body, color = Danger) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = Danger, modifier = Modifier.size(20.dp)) },
                        onClick = { showMenu = false; showRemoveConfirm = true }
                    )
                }
            }
        }

        if (showRemoveConfirm) {
            ConfirmDialog(
                title = "Remove exercise?",
                message = "${exerciseLog.exercise.name} and its ${exerciseLog.sets.size} logged set${if (exerciseLog.sets.size != 1) "s" else ""} will be removed from this workout.",
                confirmLabel = "Remove",
                onConfirm = onRemoveExercise,
                onDismiss = { showRemoveConfirm = false }
            )
        }

        if (showNoteDialog) {
            ExerciseNoteDialog(exerciseLog.exercise.name, note.orEmpty(), onSave = onSaveNote, onDismiss = { showNoteDialog = false })
        }

        if (showRestDialog) {
            RestTimerDialog(
                exerciseName = exerciseLog.exercise.name,
                currentSeconds = exerciseLog.exercise.restTimerSec,
                defaultSeconds = defaultRestSeconds,
                onSave = { seconds -> onSetRestTimer(seconds) },
                onDismiss = { showRestDialog = false }
            )
        }

        // Column headers
        if (exerciseLog.sets.isNotEmpty() || pendingCount > 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
                Text("Set",      style = SaiyanType.Small, color = TextMuted, modifier = Modifier.width(32.dp))
                Text("Previous", style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1.2f))
                Text("kg",       style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("Reps",     style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(0.8f), textAlign = TextAlign.Center)
                Spacer(Modifier.width(44.dp))
            }
        }

        // Completed sets
        exerciseLog.sets.forEachIndexed { idx, set ->
            key(set.timestampMs) {
                Box {
                    CompletedSetRow(
                        seed = "exercise ${exerciseLog.exercise.id} set ${idx + 1}",
                        set = set, setIndex = idx,
                        previousSet = previousSets.getOrNull(idx),
                        stepKg = stepKg,
                        onEdit = { kg, reps, rpe, fail -> onEditSet(idx, kg, reps, rpe, fail) },
                        onDelete = { onDeleteSet(idx) },
                        analysis = set.analysisId?.let { analysisSummaries[it] },
                        onOpenAnalysis = onOpenAnalysis,
                        onSetType = { type -> onSetType(idx, type) },
                        work = workFor(set),
                        styles = styles,
                        onSetStyle = { styleId -> onSetStyle(idx, styleId) },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                    )
                    SoundWordFlash(
                        "ドン", show = justLoggedIndex == idx,
                        big = previousSets.getOrNull(idx)?.let { set.weightKg > it.weightKg } == true,
                        onDone = { justLoggedIndex = null }, modifier = Modifier.matchParentSize()
                    )
                }
            }
            when {
                idx < exerciseLog.sets.size - 1 -> RestLabel(restLabel)
                restTimerSecondsRemaining != null ->
                    RestTimerBar(restTimerSecondsRemaining, restTimerTotalSeconds,
                        onSkipRest = onSkipRest, onAdjust = onAdjustRest,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                pendingCount > 0 -> RestLabel(restLabel)
            }
        }

        // Pending sets
        repeat(pendingCount) { pendingIdx ->
            val planned = plannedSets.getOrNull(pendingIdx)
            if (pendingIdx > 0) RestLabel(plannedSets.getOrNull(pendingIdx - 1)?.target?.restSec?.let(::formatRestLabel) ?: restLabel)
            // A planned row keeps its own numbers when the rows above it are logged.
            key(planned?.key ?: "row ${pendingIdx - plannedSets.size}") {
                PendingSetRow(
                    seed = "exercise ${exerciseLog.exercise.id} set ${exerciseLog.sets.size + pendingIdx + 1}",
                    setNumber = exerciseLog.sets.size + pendingIdx + 1,
                    previousSet = previousSets.getOrNull(exerciseLog.sets.size + pendingIdx),
                    // Start from the plan, else last time's numbers for this set, else the set above.
                    initialWeightKg = if (planned?.isWeightMissing == true) null
                    else planned?.weightKg ?: previousSets.getOrNull(exerciseLog.sets.size + pendingIdx)?.weightKg ?: lastWeight,
                    plannedWeightKg = planned?.weightKg,
                    initialReps = planned?.target?.repsMin
                        ?: previousSets.getOrNull(exerciseLog.sets.size + pendingIdx)?.reps ?: lastReps,
                    initialSetType = planned?.target?.setType ?: SetType.WORK,
                    targetLabel = planned?.targetLabel(),
                    stepKg = stepKg,
                    onLogSet = { kg, reps, rpe, fail, type ->
                        justLoggedIndex = exerciseLog.sets.size
                        onLogSet(kg, reps, rpe, fail, type, planned?.key)
                    },
                    onRemove = { onRemovePendingSet(planned?.key) },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                )
            }
        }

        // ADD SET
        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(onClick = onAddSetClicked) {
                Text("+ Add set", style = SaiyanType.Body.copy(fontWeight = FontWeight.SemiBold), color = accent)
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(text, style = SaiyanType.Body) },
    leadingIcon = { Icon(icon, null, tint = TextMuted, modifier = Modifier.size(20.dp)) },
    onClick = onClick
)

/** "Last time · 12 Dec: 100×5, 100×5, 105×3" from the previous session's sets, or null. */
internal fun lastTimeLine(previousSets: List<SetLog>): String? {
    if (previousSets.isEmpty()) return null
    val date = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date(previousSets.first().timestampMs))
    return "Last time · $date: " + previousSets.joinToString(", ") { "${it.weightKg.fmtKg()}×${it.reps}" }
}

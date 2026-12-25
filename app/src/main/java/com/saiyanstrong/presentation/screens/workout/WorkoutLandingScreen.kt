package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.ActiveProgram
import com.saiyanstrong.domain.model.PushedTemplate
import com.saiyanstrong.domain.model.TemplateExercise
import com.saiyanstrong.domain.model.WorkoutTemplate
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.DarkDrawing
import com.saiyanstrong.presentation.components.ExercisePicture
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.LiftRow
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaPanel
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isVeryBigText
import com.saiyanstrong.presentation.components.panelEnter
import com.saiyanstrong.presentation.theme.AlwaysNight
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType

@Composable
fun WorkoutLandingScreen(
    onStartEmpty: () -> Unit,
    onStartTemplate: (Long) -> Unit,
    /** Starts a new workout with all sets of a finished one. */
    onRepeat: (sessionId: Long) -> Unit,
    /** null = a new template. */
    onEditTemplate: (Long?) -> Unit,
    onOpenPrograms: () -> Unit = {},
    programCard: @Composable () -> Unit = {},
    /** The unfinished workout with the red Continue; null = none. */
    runningCard: (@Composable () -> Unit)? = null,
    viewModel: WorkoutLandingViewModel = hiltViewModel()
) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val poses by viewModel.poses.collectAsStateWithLifecycle()
    val lastSession by viewModel.lastSession.collectAsStateWithLifecycle()
    val activeProgram by viewModel.activeProgram.collectAsStateWithLifecycle()
    val pendingPushedTemplates by viewModel.pendingPushedTemplates.collectAsStateWithLifecycle()
    val isAcceptingTemplateId by viewModel.isAcceptingTemplateId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }
    WorkoutLandingContent(
        templates, poses, lastSession, activeProgram, pendingPushedTemplates, isAcceptingTemplateId, snackbarHostState,
        onStartEmpty, onStartTemplate, onRepeat, onEditTemplate, onOpenPrograms,
        onDeleteTemplate = viewModel::onDeleteTemplate, onAcceptPushedTemplate = viewModel::onAcceptPushedTemplate,
        programCard = programCard, runningCard = runningCard
    )
}

@Composable
private fun WorkoutLandingContent(
    templates: List<WorkoutTemplate>,
    poses: Map<Int, HeroPose>,
    lastSession: LastSessionPreview?,
    /** Null = still loading, so the red button doesn't change places. */
    activeProgram: List<ActiveProgram>?,
    pendingPushedTemplates: List<PushedTemplate>,
    isAcceptingTemplateId: String?,
    snackbarHostState: SnackbarHostState,
    onStartEmpty: () -> Unit,
    onStartTemplate: (Long) -> Unit,
    /** Starts a new workout with all sets of a finished one. */
    onRepeat: (sessionId: Long) -> Unit,
    onEditTemplate: (Long?) -> Unit,
    onOpenPrograms: () -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onAcceptPushedTemplate: (PushedTemplate) -> Unit,
    programCard: @Composable () -> Unit,
    runningCard: (@Composable () -> Unit)?
) {
    val colors = LocalManga.current
    Scaffold(
        containerColor = colors.paper,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(snackbarData = data, containerColor = colors.ink, contentColor = colors.onInk, actionColor = colors.onInk)
            }
        }
    ) { padding ->
        val perRow = if (isVeryBigText()) 1 else 2
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = SaiyanSpacing.Screen, end = SaiyanSpacing.Screen, bottom = SaiyanSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(SaiyanSpacing.Gap)
        ) {
            item { ScreenHeader(title = "Workout", horizontalPadding = 0.dp) }
            item {
                Column(Modifier.panelEnter(0)) {
                    runningCard?.invoke()
                    programCard()
                    // One red button: the running workout, else the program's day (both on their cards), else this one.
                    when {
                        activeProgram == null -> Unit
                        activeProgram.isEmpty() && runningCard == null -> MangaButton("Empty workout", onStartEmpty, Modifier.fillMaxWidth())
                        else -> SecondaryButton("Empty workout", onStartEmpty, Modifier.fillMaxWidth())
                    }
                }
            }
            lastSession?.let { last ->
                item {
                    LiftRow(
                        "repeat last", "Repeat last workout", last.exerciseNames.joinToString(", "), { onRepeat(last.id) }, Modifier.panelEnter(1),
                        arrow = Icons.AutoMirrored.Filled.KeyboardArrowRight
                    ) { ExercisePicture(last.art, it, dark = true) }
                }
            }
            item { ProgramsRow(activeProgram?.firstOrNull(), onOpenPrograms, Modifier.panelEnter(2)) }

            if (pendingPushedTemplates.isNotEmpty()) {
                item { SectionTitle("From your coach", Modifier.padding(top = 14.dp)) }
                items(pendingPushedTemplates, key = { "coach ${it.id}" }) { pending ->
                    PendingPushedTemplateCard(pending, isAccepting = isAcceptingTemplateId == pending.id, onAccept = { onAcceptPushedTemplate(pending) })
                }
            }

            item {
                SectionTitle(
                    if (templates.isEmpty()) "My templates" else "My templates (${templates.size})",
                    modifier = Modifier.padding(top = 14.dp),
                    action = "New template", onAction = { onEditTemplate(null) }
                )
            }
            if (templates.isEmpty()) item {
                MangaPanel("no templates") {
                    Text("No templates yet", style = SaiyanType.Heading, color = colors.ink)
                    Text(
                        "Tap New template to plan one, or finish a workout and tap Save as template.",
                        style = SaiyanType.Small, color = colors.muted, modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            items(templates.chunked(perRow), key = { row -> "template ${row.first().id}" }) { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { template ->
                        TemplateCard(
                            template, template.exerciseIds.take(2).map { LiftArt(it, poses[it] ?: HeroPose.PLATE) },
                            onStart = { onStartTemplate(template.id) }, onEdit = { onEditTemplate(template.id) },
                            onDelete = { onDeleteTemplate(template.id) }, modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (templates.isNotEmpty()) item {
                Text("Tap a template to start it. Hold it to delete.", style = SaiyanType.Small, color = colors.muted)
            }
        }
    }
}

/** With the number of weeks on its tile while a program runs. */
@Composable
private fun ProgramsRow(active: ActiveProgram?, onClick: () -> Unit, modifier: Modifier) = LiftRow(
    "programs", "Programs",
    active?.let { "${it.program.name}, week ${it.position.week} of ${it.program.weeks}" } ?: "Plan your training week by week",
    onClick, modifier, arrow = Icons.AutoMirrored.Filled.KeyboardArrowRight
) { tile ->
    if (active == null) DarkDrawing(HeroPose.PLATE, tile)
    else AlwaysNight {
        Box(tile.background(LocalManga.current.paper).padding(8.dp), contentAlignment = Alignment.Center) {
            FitText("${active.program.weeks}", SaiyanType.Display, LocalManga.current.ink, centered = true)
        }
    }
}

@Composable
private fun PendingPushedTemplateCard(pending: PushedTemplate, isAccepting: Boolean, onAccept: () -> Unit) {
    val colors = LocalManga.current
    MangaPanel("coach ${pending.id}") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(pending.name, style = SaiyanType.Heading, color = colors.ink)
                Text(
                    "From ${pending.coachName ?: "your coach"}, ${pending.exerciseIds.size} exercises",
                    style = SaiyanType.Small, color = colors.muted
                )
            }
            SmallButton(if (isAccepting) "Adding…" else "Add", onAccept, enabled = !isAccepting, seed = "add coach template")
        }
    }
}

/** Two lifts of the template, its name and exercises. A tap starts it, a long press asks to delete it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TemplateCard(
    template: WorkoutTemplate, art: List<LiftArt>, onStart: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier
) {
    val colors = LocalManga.current
    var showConfirm by remember { mutableStateOf(false) }
    if (showConfirm) {
        ConfirmDialog(
            title = "Delete template?",
            message = "\"${template.name}\" (${template.exerciseIds.size} exercises) will be permanently deleted.",
            onConfirm = onDelete,
            onDismiss = { showConfirm = false }
        )
    }
    Column(
        modifier.cutBox("template ${template.id}", colors.panel, colors.ink, clip = true).combinedClickable(
            onClickLabel = "Start", onLongClickLabel = "Delete", role = Role.Button, onLongClick = { showConfirm = true }, onClick = onStart
        )
    ) {
        Row(Modifier.fillMaxWidth().height(84.dp)) {
            art.ifEmpty { listOf(LiftArt(null, HeroPose.PLATE)) }.forEach {
                ExercisePicture(it, Modifier.weight(1f).fillMaxHeight(), dark = true)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 4.dp)) {
            Text(template.name, style = SaiyanType.Heading, color = colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (template.isFromCoach) Text("From coach", style = SaiyanType.Small, color = colors.ink)
            Text(
                template.exerciseNames.joinToString(", "), style = SaiyanType.Small, color = colors.muted,
                maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val count = template.exerciseIds.size
                Text(if (count == 1) "1 exercise" else "$count exercises", style = SaiyanType.Small, color = colors.ink, modifier = Modifier.weight(1f))
                Box(
                    Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onEdit).padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Edit", style = SaiyanType.Body.copy(textDecoration = TextDecoration.Underline), color = colors.ink) }
            }
        }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.7f)
@Composable
private fun WorkoutLandingPreview() = SaiyanTheme {
    fun template(id: Long, name: String, vararg exercises: Pair<Int, String>) =
        WorkoutTemplate(id, name, 0, exercises.map { TemplateExercise(it.first, it.second) }, isFromCoach = id == 3L)
    WorkoutLandingContent(
        templates = listOf(
            template(1, "Heavy lower", 1 to "Squat", 2 to "Deadlift", 4 to "Leg press"),
            template(2, "Upper push", 3 to "Bench press", 5 to "Overhead press", 6 to "Dips"),
            template(3, "Pull day", 4 to "Barbell row")
        ),
        poses = mapOf(1 to HeroPose.SQUAT, 2 to HeroPose.DEADLIFT, 3 to HeroPose.BENCH, 5 to HeroPose.OVERHEAD_PRESS),
        lastSession = LastSessionPreview(1, listOf("Bench press", "Row", "Dips", "Curl"), LiftArt(null, HeroPose.BENCH)),
        activeProgram = emptyList(), pendingPushedTemplates = emptyList(), isAcceptingTemplateId = null, snackbarHostState = SnackbarHostState(),
        onStartEmpty = {}, onStartTemplate = {}, onRepeat = {}, onEditTemplate = {}, onOpenPrograms = {},
        onDeleteTemplate = {}, onAcceptPushedTemplate = {}, programCard = {}, runningCard = null
    )
}

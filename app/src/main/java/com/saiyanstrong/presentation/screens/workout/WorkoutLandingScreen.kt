package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.PushedTemplate
import com.saiyanstrong.domain.model.WorkoutTemplate
import com.saiyanstrong.presentation.components.ArmorCard
import com.saiyanstrong.presentation.components.ConfirmDialog
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SectionTitle
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ArmorShape
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void

@Composable
fun WorkoutLandingScreen(
    onStartEmpty: () -> Unit,
    onStartTemplate: (Long) -> Unit,
    onRepeatLast: () -> Unit,
    /** null = a new template. */
    onEditTemplate: (Long?) -> Unit,
    onOpenPrograms: () -> Unit = {},
    programCard: @Composable () -> Unit = {},
    viewModel: WorkoutLandingViewModel = hiltViewModel()
) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val lastSession by viewModel.lastSession.collectAsStateWithLifecycle()
    val pendingPushedTemplates by viewModel.pendingPushedTemplates.collectAsStateWithLifecycle()
    val isAcceptingTemplateId by viewModel.isAcceptingTemplateId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        containerColor = Void,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(snackbarData = data, containerColor = ArmorRaised, contentColor = TextHigh, actionColor = GiOrange)
            }
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = SaiyanSpacing.Screen, end = SaiyanSpacing.Screen, bottom = SaiyanSpacing.Screen),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ScreenHeader(title = "Workout", horizontalPadding = 0.dp)
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    programCard()
                    SaiyanButton(onClick = onStartEmpty, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start an empty workout", style = SaiyanType.Heading)
                    }
                }
            }

            lastSession?.let { last ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ArmorCard(onClick = onRepeatLast) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, null, tint = LocalSaiyanAccent.current, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Repeat last workout", style = SaiyanType.Heading, color = TextHigh)
                                Text(
                                    last.exerciseNames.joinToString(", "),
                                    style = SaiyanType.Small, color = TextMuted,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                ArmorCard(onClick = onOpenPrograms) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DateRange, null, tint = LocalSaiyanAccent.current, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Programs", style = SaiyanType.Heading, color = TextHigh)
                            Text("Plan your training week by week", style = SaiyanType.Small, color = TextMuted)
                        }
                    }
                }
            }

            if (pendingPushedTemplates.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle("From your coach", modifier = Modifier.padding(top = 14.dp))
                }
                items(pendingPushedTemplates, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { pending ->
                    PendingPushedTemplateCard(
                        pending = pending,
                        isAccepting = isAcceptingTemplateId == pending.id,
                        onAccept = { viewModel.onAcceptPushedTemplate(pending) }
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionTitle(
                    if (templates.isEmpty()) "My templates" else "My templates (${templates.size})",
                    modifier = Modifier.padding(top = 14.dp),
                    action = "New template", onAction = { onEditTemplate(null) }
                )
            }

            if (templates.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ArmorCard {
                        Text("No templates yet", style = SaiyanType.Heading, color = TextHigh)
                        Text(
                            "Tap New template to plan one, or finish a workout and tap Save as template.",
                            style = SaiyanType.Small, color = TextMuted, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                items(templates, key = { it.id }) { template ->
                    TemplateCard(
                        template = template,
                        onStart = { onStartTemplate(template.id) },
                        onEdit = { onEditTemplate(template.id) },
                        onDelete = { viewModel.onDeleteTemplate(template.id) }
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text("Tap a template to start it. Hold it to delete.", style = SaiyanType.Small, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun PendingPushedTemplateCard(
    pending: PushedTemplate,
    isAccepting: Boolean,
    onAccept: () -> Unit
) {
    ArmorCard(highlight = GiOrange) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Groups, null, tint = GiOrange, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(pending.name, style = SaiyanType.Heading, color = TextHigh)
                Text(
                    "From ${pending.coachName ?: "your coach"}, ${pending.exerciseIds.size} exercises",
                    style = SaiyanType.Small, color = TextMuted
                )
            }
            TextButton(onClick = onAccept, enabled = !isAccepting) {
                Text(if (isAccepting) "Adding…" else "Add", style = SaiyanType.Body, color = GiOrange)
            }
        }
    }
}

@Composable
private fun TemplateCard(
    template: WorkoutTemplate,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
        Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(ArmorShape)
            .background(Armor)
            .border(1.dp, Hairline, ArmorShape)
            .pointerInput(template.id) {
                detectTapGestures(onTap = { onStart() }, onLongPress = { showConfirm = true })
            }
            .padding(12.dp)
    ) {
        Text(template.name, style = SaiyanType.Heading, color = TextHigh, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (template.isFromCoach) Text("From coach", style = SaiyanType.Small, color = GiOrange)
        Spacer(Modifier.height(4.dp))
        Text(
            template.exerciseNames.joinToString(", "),
            style = SaiyanType.Small, color = TextMuted,
            maxLines = 3, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${template.exerciseIds.size} exercises", style = SaiyanType.Small, color = TextMuted, modifier = Modifier.weight(1f))
            Text(
                "Edit", style = SaiyanType.Body, color = LocalSaiyanAccent.current,
                modifier = Modifier.clip(ChipShape).clickable(onClick = onEdit).padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

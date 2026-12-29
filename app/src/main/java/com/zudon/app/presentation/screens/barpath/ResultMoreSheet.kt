package com.zudon.app.presentation.screens.barpath

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.ConfirmDialog
import com.zudon.app.presentation.components.DeleteButton
import com.zudon.app.presentation.components.MangaDialog
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.SwitchRow
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import kotlinx.coroutines.launch

/** Everything on the result that isn't needed all the time. Numbers and path colour keep the sheet open. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResultMoreSheet(
    canShareCard: Boolean,
    canTrim: Boolean,
    showNumbers: Boolean,
    colorBySpeed: Boolean,
    canReport: Boolean,
    onRepCard: () -> Unit,
    onTrim: () -> Unit,
    canFixPlate: Boolean,
    /** Null = there is no plate on this video. */
    onFixPlateSize: (() -> Unit)?,
    canChangeLift: Boolean,
    isInRunningWorkout: Boolean,
    onChangeLift: () -> Unit,
    onToggleNumbers: () -> Unit,
    onTogglePathColor: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun closeThen(action: () -> Unit) {
        scope.launch {
            sheetState.hide()
            onDismiss()
            action()
        }
    }
    MangaSheet("result more", onDismiss, sheetState) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            MoreItem(Icons.Filled.Image, "Rep card", enabled = canShareCard) { closeThen(onRepCard) }
            MoreItem(Icons.Filled.ContentCut, "Trim the video", enabled = canTrim) { closeThen(onTrim) }
            if (onFixPlateSize != null) MoreItem(Icons.Filled.Adjust, "Fix plate size", enabled = canFixPlate) { closeThen(onFixPlateSize) }
            MoreItem(
                Icons.Filled.Edit, "Change exercise", enabled = canChangeLift, value = if (isInRunningWorkout) "After the workout" else null
            ) { closeThen(onChangeLift) }
            MoreItem(Icons.Filled.Straighten, "Numbers on the video", value = if (showNumbers) "On" else "Off", onClick = onToggleNumbers)
            MoreItem(Icons.Filled.Palette, "Path colour", value = if (colorBySpeed) "Speed" else "Single colour", onClick = onTogglePathColor)
            MoreItem(Icons.Filled.Flag, "Report a tracking problem", enabled = canReport) { closeThen(onReport) }
            DeleteButton(
                "Delete this analysis", { closeThen(onDelete) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun MoreItem(icon: ImageVector, label: String, enabled: Boolean = true, value: String? = null, onClick: () -> Unit) {
    val colors = LocalManga.current
    val color = if (enabled) colors.ink else colors.muted
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Text(label, style = ZudonType.Body, color = color, modifier = Modifier.weight(1f))
        value?.let { Text(it, style = ZudonType.Heading, color = color) }
    }
}

/** "The video shows N reps, the set says M. Update the set?" */
@Composable
internal fun RepMismatchDialog(repMismatch: Pair<Int, Int>?, onAccept: () -> Unit, onDismiss: () -> Unit) {
    val (videoReps, setReps) = repMismatch ?: return
    MangaDialog(
        "Rep count", onDismiss,
        buttons = {
            SmallButton("Keep $setReps", onDismiss, Modifier.weight(1f), seed = "Keep")
            SmallButton("Update", onAccept, Modifier.weight(1f), solid = true)
        }
    ) {
        Text(
            "The video shows $videoReps ${if (videoReps == 1) "rep" else "reps"}, the set says $setReps. Update the set?",
            style = ZudonType.Body, color = LocalManga.current.ink
        )
    }
}

@Composable
internal fun DeleteAnalysisDialog(isSaved: Boolean, keepsVideo: Boolean, onDelete: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    title = "Delete analysis",
    message = if (isSaved) "Delete this saved analysis and its video? This can't be undone." else "Discard this analysis?" + if (keepsVideo) " The video stays, you can analyse it again." else "",
    onConfirm = onDelete, onDismiss = onDismiss
)

/** "Report a tracking problem": the clip is off unless it's switched on; the zip opens in the share sheet. */
@Composable
internal fun ReportProblemDialog(onSend: (includeClip: Boolean) -> Unit, onDismiss: () -> Unit) {
    var includeClip by remember { mutableStateOf(false) }
    MangaDialog(
        "Report a tracking problem", onDismiss,
        buttons = {
            SmallButton("Cancel", onDismiss, Modifier.weight(1f))
            SmallButton("Send", { onSend(includeClip) }, Modifier.weight(1f), solid = true)
        }
    ) {
        Text(
            "Makes a zip with the tracked frames, the analysis settings and results, the app version, phone model and Android version. " +
                "You choose where to send it.",
            style = ZudonType.Body, color = LocalManga.current.ink
        )
        SwitchRow("Include the trimmed video clip", includeClip, { includeClip = it })
    }
}

@Preview(name = "Report", widthDp = 360)
@Preview(name = "Report, big text", widthDp = 320, fontScale = 1.5f)
@Composable
private fun ReportProblemPreview() = AlwaysNight { ReportProblemDialog({}, {}) }

@Preview(name = "Rep count, big text", widthDp = 320, fontScale = 1.5f)
@Composable
private fun RepMismatchPreview() = AlwaysNight { RepMismatchDialog(5 to 4, {}, {}) }

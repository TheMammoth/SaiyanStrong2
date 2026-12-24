package com.saiyanstrong.presentation.screens.barpath

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.PostVideoOptions
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.VideoGallerySaver

private val SIDE_CHOICES_WIDTH = 340.dp

/**
 * "Save video": a playing preview of exactly what's exported, what goes into it, and Save / Share. Takes the
 * place of the result screen and uses its player.
 */
@Composable
internal fun PostVideoSheet(
    playback: ResultPlayback,
    uiState: BarPathCaptureUiState,
    post: PostVideoState,
    onOptionsChanged: (PostVideoOptions) -> Unit,
    onExport: (painter: OverlayPainter, share: Boolean) -> Unit,
    onCancel: () -> Unit,
    onClose: () -> Unit,
) {
    val reps = remember(uiState.repResults) { uiState.repResults.mapNotNull { it.analysis.metrics } }
    val painter = rememberOverlayPainter(uiState, reps, post.options.showNumbers, post.options.showLabel)
    val range = uiState.postRange(post)
    val running = post.export is VideoExport.Running
    val view = LocalView.current
    BackHandler(onBack = onClose)
    LaunchedEffect(playback, range) { playback.loopOver(range) }
    LaunchedEffect(playback, running) { playback.hold(running) }
    DisposableEffect(playback) {
        onDispose {
            playback.loopOver(null)
            playback.hold(false)
        }
    }
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    val choices: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VideoChoices(post, enabled = !running, onOptionsChanged)
            Text(
                "You get exactly what you see here.", style = SaiyanType.Small, color = TextMuted,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            ExportButtons(post.export, onExport = { share -> onExport(painter, share) }, onCancel = onCancel)
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(MatteBlack).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        val sideways = maxWidth > maxHeight
        val choicesMaxHeight = maxHeight * 0.6f
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title = "Save video", actions = {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close", tint = TextHigh) }
            })
            if (sideways) {
                Row(Modifier.weight(1f)) {
                    ResultVideoSurface(playback, painter, hasCloseButton = false, modifier = Modifier.weight(1f).fillMaxHeight())
                    choices(Modifier.width(SIDE_CHOICES_WIDTH).fillMaxHeight())
                }
            } else {
                ResultVideoSurface(playback, painter, hasCloseButton = false, modifier = Modifier.weight(1f).fillMaxWidth())
                choices(Modifier.fillMaxWidth().heightIn(max = choicesMaxHeight))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoChoices(post: PostVideoState, enabled: Boolean, onChange: (PostVideoOptions) -> Unit) {
    val options = post.options
    post.repNumber?.let { rep ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SaiyanChip("Whole clip", selected = options.wholeClip, onClick = { if (enabled) onChange(options.copy(wholeClip = true)) })
            SaiyanChip("Only rep $rep", selected = !options.wholeClip, onClick = { if (enabled) onChange(options.copy(wholeClip = false)) })
        }
    }
    ChoiceRow("Numbers", "Speed and height live, then the results", options.showNumbers, enabled) { onChange(options.copy(showNumbers = it)) }
    ChoiceRow("Lift and weight", "The line at the top", options.showLabel, enabled) { onChange(options.copy(showLabel = it)) }
}

@Composable
private fun ChoiceRow(title: String, explanation: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = SaiyanType.Body, color = TextHigh)
            Text(explanation, style = SaiyanType.Small, color = TextMuted)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun ExportButtons(export: VideoExport, onExport: (share: Boolean) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    when (export) {
        is VideoExport.Running -> {
            Text("Making the video: ${export.percent}%", style = SaiyanType.Body, color = TextHigh)
            LinearProgressIndicator(progress = { export.percent / 100f }, modifier = Modifier.fillMaxWidth())
            SecondaryButton("Cancel", onClick = onCancel, modifier = Modifier.fillMaxWidth())
            return
        }
        is VideoExport.Failed -> MessageRow("The video couldn't be made. Your analysis is still here.", isError = true, action = "Try again") {
            onExport(export.toShare)
        }
        is VideoExport.Saved -> MessageRow("Saved to your gallery", isError = false, action = "Open") {
            val open = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(export.uri), "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { context.startActivity(open) } // no app that plays videos
        }
        VideoExport.Idle -> Unit
    }
    if (VideoGallerySaver.isSupported) {
        SaiyanButton(onClick = { onExport(false) }, modifier = Modifier.fillMaxWidth()) { Text("Save to my phone") }
        SecondaryButton("Share", onClick = { onExport(true) }, modifier = Modifier.fillMaxWidth())
    } else {
        SaiyanButton(onClick = { onExport(true) }, modifier = Modifier.fillMaxWidth()) { Text("Share") }
    }
}

@Composable
private fun MessageRow(message: String, isError: Boolean, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message, style = SaiyanType.Body, color = if (isError) DangerRed else TextHigh, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) { Text(action) }
    }
}

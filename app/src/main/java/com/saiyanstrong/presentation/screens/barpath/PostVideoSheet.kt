package com.saiyanstrong.presentation.screens.barpath

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.model.PostVideoOptions
import com.saiyanstrong.presentation.components.MangaButton
import com.saiyanstrong.presentation.components.MangaIconButton
import com.saiyanstrong.presentation.components.ProgressBar
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SegmentedChoice
import com.saiyanstrong.presentation.components.SwitchRow
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.AlwaysNight
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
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

    val colors = LocalManga.current
    val choices: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VideoChoices(post, enabled = !running, onOptionsChanged)
            Text(
                "You get exactly what you see here.", style = SaiyanType.Small, color = colors.ink,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            ExportButtons(post.export, onExport = { share -> onExport(painter, share) }, onCancel = onCancel)
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(colors.paper).windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    ) {
        val sideways = maxWidth > maxHeight
        val choicesMaxHeight = maxHeight * 0.6f
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title = "Save video", actions = {
                MangaIconButton(Icons.Filled.Close, "Close", onClose, Modifier.padding(end = 12.dp))
            })
            if (sideways) {
                Row(Modifier.weight(1f)) {
                    ResultVideoSurface(playback, painter, hasCloseButton = false, modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp, bottom = 12.dp).pictureFrame())
                    choices(Modifier.width(SIDE_CHOICES_WIDTH).fillMaxHeight())
                }
            } else {
                ResultVideoSurface(playback, painter, hasCloseButton = false, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).pictureFrame())
                choices(Modifier.fillMaxWidth().heightIn(max = choicesMaxHeight))
            }
        }
    }
}

@Composable
private fun VideoChoices(post: PostVideoState, enabled: Boolean, onChange: (PostVideoOptions) -> Unit) {
    val options = post.options
    post.repNumber?.let { rep ->
        SegmentedChoice(
            listOf(true to "Whole clip", false to "Only rep $rep"), options.wholeClip, { if (enabled) onChange(options.copy(wholeClip = it)) }
        )
    }
    SwitchRow(
        "Numbers", options.showNumbers, { onChange(options.copy(showNumbers = it)) }, hint = "Speed and height live, then the results", enabled = enabled
    )
    SwitchRow("Lift and weight", options.showLabel, { onChange(options.copy(showLabel = it)) }, hint = "The line at the top", enabled = enabled)
}

@Composable
private fun ExportButtons(export: VideoExport, onExport: (share: Boolean) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    when (export) {
        is VideoExport.Running -> {
            Text("Making the video: ${export.percent}%", style = SaiyanType.Body, color = LocalManga.current.ink)
            ProgressBar(export.percent / 100f, Modifier.fillMaxWidth())
            SecondaryButton("Cancel", onClick = onCancel, modifier = Modifier.fillMaxWidth())
            return
        }
        is VideoExport.Failed -> WarningBox(
            "The video couldn't be made. Your analysis is still here.", "export failed", action = "Try again", onAction = { onExport(export.toShare) }
        )
        is VideoExport.Saved -> NoticeBox("Saved to your gallery", "export saved", action = "Open") {
            val open = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(export.uri), "video/mp4")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { context.startActivity(open) } // no app that plays videos
        }
        VideoExport.Idle -> Unit
    }
    if (VideoGallerySaver.isSupported) {
        MangaButton("Save to my phone", { onExport(false) }, Modifier.fillMaxWidth())
        SecondaryButton("Share", onClick = { onExport(true) }, modifier = Modifier.fillMaxWidth())
    } else {
        MangaButton("Share", { onExport(true) }, Modifier.fillMaxWidth())
    }
}

@Preview(name = "Making the video", widthDp = 360)
@Preview(name = "Small phone, big text", widthDp = 320, fontScale = 1.5f)
@Composable
private fun SaveVideoPreview() = SaiyanTheme {
    AlwaysNight {
        Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VideoChoices(PostVideoState(repNumber = 2), enabled = true, onChange = {})
            ExportButtons(VideoExport.Running(40), onExport = {}, onCancel = {})
            ExportButtons(VideoExport.Failed(toShare = false), onExport = {}, onCancel = {})
        }
    }
}

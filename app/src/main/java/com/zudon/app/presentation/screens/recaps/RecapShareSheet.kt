package com.zudon.app.presentation.screens.recaps

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaSheet
import com.zudon.app.presentation.components.ProgressBar
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.screens.barpath.NoticeBox
import com.zudon.app.presentation.screens.barpath.WarningBox
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.VideoGallerySaver

internal enum class ShareStep { CHOICE, VIDEO }

private const val VIDEO_FAILED = "The video couldn't be made. Your recap is still here."

/** "Share recap": a picture or a video. Closing it doesn't stop a video that is being made. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecapShareSheet(
    step: ShareStep, video: RecapVideo, onPicture: () -> Unit, onVideo: () -> Unit, onMake: () -> Unit, onCancel: () -> Unit,
    onShare: () -> Unit, onSave: () -> Unit, onDismiss: () -> Unit,
) = MangaSheet("share recap", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (step) {
            ShareStep.CHOICE -> {
                SheetTitle("Share recap")
                SecondaryButton("Picture", onPicture, Modifier.fillMaxWidth())
                SecondaryButton("Video", onVideo, Modifier.fillMaxWidth())
            }
            ShareStep.VIDEO -> {
                SheetTitle("Video")
                VideoStep(video, onMake, onCancel, onShare, onSave)
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) = Text(text, style = ZudonType.Title, color = LocalManga.current.ink)

@Composable
private fun VideoStep(video: RecapVideo, onMake: () -> Unit, onCancel: () -> Unit, onShare: () -> Unit, onSave: () -> Unit) {
    val colors = LocalManga.current
    when (video) {
        is RecapVideo.Offer -> {
            Text(video.text, style = ZudonType.Body, color = colors.ink)
            video.otherLabel?.let { NoticeBox("The video \"$it\" is still being made. A new one stops it.", "other video") }
            MangaButton("Make the video", onMake, Modifier.fillMaxWidth())
        }
        is RecapVideo.Making -> {
            KeepScreenOn()
            Text("Making the video: ${video.percent}%", style = ZudonType.Body, color = colors.ink)
            ProgressBar(video.percent / 100f, Modifier.fillMaxWidth())
            Text("It goes on when you leave this page.", style = ZudonType.Small, color = colors.ink)
            SecondaryButton("Cancel", onCancel, Modifier.fillMaxWidth())
        }
        is RecapVideo.Ready -> ReadyVideo(video.save, onShare, onSave)
        RecapVideo.Failed -> WarningBox(VIDEO_FAILED, "recap video failed", action = "Try again", onAction = onMake)
    }
}

@Composable
private fun ReadyVideo(save: GallerySave, onShare: () -> Unit, onSave: () -> Unit) {
    val context = LocalContext.current
    Text("Your video is ready.", style = ZudonType.Body, color = LocalManga.current.ink)
    when (save) {
        is GallerySave.Saved -> NoticeBox("Saved to your gallery", "recap video saved", action = "Open") {
            val open = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(save.uri), "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { context.startActivity(open) } // no app that plays videos
        }
        GallerySave.Failed -> WarningBox("The video couldn't be saved. You can still share it.", "recap video not saved", action = "Try again", onAction = onSave)
        GallerySave.NotYet, GallerySave.Saving -> Unit
    }
    MangaButton("Share", onShare, Modifier.fillMaxWidth())
    if (VideoGallerySaver.isSupported && (save == GallerySave.NotYet || save == GallerySave.Saving)) {
        SecondaryButton("Save to gallery", onSave, Modifier.fillMaxWidth(), enabled = save == GallerySave.NotYet)
    }
}

/** With the screen off, Android may slow the app down. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** On the page of the recap: its video is being made, is ready, or failed. */
@Composable
internal fun VideoNotice(video: RecapVideo, onShow: () -> Unit) {
    when (video) {
        is RecapVideo.Offer -> Unit
        is RecapVideo.Making -> NoticeBox("Making the video: ${video.percent}%", "recap video", action = "Show", onAction = onShow)
        is RecapVideo.Ready -> NoticeBox("Your video is ready.", "recap video", action = "Show", onAction = onShow)
        RecapVideo.Failed -> WarningBox(VIDEO_FAILED, "recap video", action = "Show", onAction = onShow)
    }
}

@ScreenPreviews
@Composable
private fun VideoStepPreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.panel).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VideoStep(RecapVideo.Offer("Your exercises, kg and PRs of this week, with sound. About 11 seconds.", "Week of 14 Dec 2026"), {}, {}, {}, {})
        VideoStep(RecapVideo.Making(40), {}, {}, {}, {})
        VideoStep(RecapVideo.Ready(GallerySave.NotYet), {}, {}, {}, {})
        VideoStep(RecapVideo.Failed, {}, {}, {}, {})
    }
}

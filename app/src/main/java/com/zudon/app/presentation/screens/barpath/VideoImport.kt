package com.zudon.app.presentation.screens.barpath

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

internal const val UNREADABLE_VIDEO =
    "Couldn't read that video. If it's only in the cloud, download it to your phone first, then pick it again."

private const val VIDEOS = "video/*"

/** The two ways to a video that is already there. */
internal class VideoImport(val fromGallery: () -> Unit, val fromFiles: () -> Unit)

/** [onResult] gets null when nothing was picked. Without an app for one of the ways, Android's photo picker opens. */
@Composable
internal fun rememberVideoImport(onResult: (Uri?) -> Unit): VideoImport {
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), onResult)
    val gallery = rememberLauncherForActivityResult(PickFromGallery(), onResult)
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), onResult)
    fun orPhotoPicker(open: () -> Unit) = try {
        open()
    } catch (_: ActivityNotFoundException) {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
    }
    return VideoImport(
        fromGallery = { orPhotoPicker { gallery.launch(Unit) } },
        fromFiles = { orPhotoPicker { files.launch(arrayOf(VIDEOS)) } }
    )
}

/** The phone's own gallery app. The photo picker can be tied to a cloud app and then leaves out new videos. */
private class PickFromGallery : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_PICK).setDataAndType(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, VIDEOS)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}

@Composable
internal fun BrowseFilesLink(onClick: () -> Unit, enabled: Boolean = true) {
    val colors = LocalManga.current
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            buildAnnotatedString {
                append("Can't find your video? ")
                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append("Browse files") }
            },
            style = ZudonType.Small, color = if (enabled) colors.ink else colors.muted, textAlign = TextAlign.Center
        )
    }
}

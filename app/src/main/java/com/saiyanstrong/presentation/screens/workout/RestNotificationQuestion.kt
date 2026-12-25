package com.saiyanstrong.presentation.screens.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.saiyanstrong.presentation.components.MangaDialog
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** Once, at the first rest (Android 13 and newer): why the app wants to show notifications, then the question of Android itself. */
@Composable
internal fun RestNotificationQuestion(onAsked: () -> Unit, onAllowed: () -> Unit) {
    val context = LocalContext.current
    val isNeeded = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    }
    if (!isNeeded) return
    var isAsking by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        if (isAllowed) onAllowed()
        onAsked() // last: it takes this question away
    }
    if (!isAsking) MangaDialog(
        "The rest on your lock screen", onDismiss = onAsked,
        buttons = {
            SmallButton("Not now", onAsked, Modifier.weight(1f))
            SmallButton(
                "Yes", { isAsking = true; launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }, Modifier.weight(1f), solid = true
            )
        }
    ) {
        Text(
            "See the time that is left when the phone is locked, with −30, +30 and Skip. Android asks for your OK.",
            style = SaiyanType.Body, color = LocalManga.current.ink
        )
    }
}

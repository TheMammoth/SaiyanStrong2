package com.saiyanstrong.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.domain.model.AppUpdate
import com.saiyanstrong.presentation.components.ProgressBar
import com.saiyanstrong.presentation.components.RowLine
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType

/** The same text as PRIVACY_POLICY.md; GitHub Pages serves docs/ of the branch `main`. */
internal const val PRIVACY_URL = "https://themammoth.github.io/SaiyanStrong2/privacy.html"

/** The export, the intro, the privacy policy, the version and its updates. [export] = the first line. */
@Composable
internal fun AppSection(
    onReplayIntro: () -> Unit, onOpenPrivacy: () -> Unit,
    checkState: UpdateCheckState, downloadState: DownloadState, onCheckForUpdate: () -> Unit, onDownload: (AppUpdate) -> Unit,
    export: @Composable () -> Unit = { DataExportSection() },
) {
    // Play Store policy forbids apps that update themselves, so that version has no updates here.
    val hasUpdates = BuildConfig.DISTRIBUTION == "github"
    SectionHeader("Data and app")
    SettingsPanel("data and app") {
        export()
        RowLine()
        ActionRow("Replay intro", onReplayIntro)
        RowLine()
        ActionRow("Privacy policy", onOpenPrivacy, hint = "Opens in your browser")
        RowLine()
        ValueRow("ZUDON", "v${BuildConfig.VERSION_NAME}", hint = "Build ${BuildConfig.VERSION_CODE}", sidePadding = SettingsPadding)
        if (hasUpdates) {
            RowLine()
            UpdateLines(checkState, downloadState, onCheckForUpdate, onDownload)
        }
        RowLine()
        TechnicalDetails(hasUpdates)
    }
}

@Composable
private fun UpdateLines(checkState: UpdateCheckState, downloadState: DownloadState, onCheck: () -> Unit, onDownload: (AppUpdate) -> Unit) {
    ActionRow(
        "Check for updates", onCheck,
        value = when (checkState) {
            is UpdateCheckState.Idle -> "Not checked yet"
            is UpdateCheckState.Checking -> "Checking GitHub…"
            is UpdateCheckState.UpToDate -> "Up to date ✓"
            is UpdateCheckState.UpdateAvailable -> "Update available!"
            is UpdateCheckState.Error -> "Error"
        },
        enabled = checkState !is UpdateCheckState.Checking
    )
    if (checkState is UpdateCheckState.Error) SettingsError(checkState.message)
    if (checkState !is UpdateCheckState.UpdateAvailable) return
    val colors = LocalManga.current
    val update = checkState.update
    Column(Modifier.padding(horizontal = SettingsPadding).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("You have v${BuildConfig.VERSION_NAME}. The latest is ${update.tagName}.", style = SaiyanType.Body, color = colors.ink)
        when (downloadState) {
            is DownloadState.InProgress -> {
                Text("Downloading… ${downloadState.percent}%", style = SaiyanType.Body, color = colors.ink)
                ProgressBar(downloadState.percent / 100f, Modifier.fillMaxWidth())
            }
            is DownloadState.Failed -> {
                Text("! Download failed: ${downloadState.reason}", style = SaiyanType.Small, color = colors.redText)
                SmallButton("Retry download", { onDownload(update) }, Modifier.fillMaxWidth(), solid = true)
            }
            else -> SmallButton("Download ${update.tagName}", { onDownload(update) }, Modifier.fillMaxWidth(), solid = true, seed = "download")
        }
    }
}

/** For reporting a problem: closed until it's tapped. */
@Composable
private fun TechnicalDetails(hasUpdates: Boolean) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    ValueRow(
        "Technical details", null, sidePadding = SettingsPadding, onClick = { isOpen = !isOpen },
        end = {
            Icon(
                if (isOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isOpen) "Hide" else "Show", tint = LocalManga.current.ink
            )
        }
    )
    if (!isOpen) return
    ValueRow("Package", "com.saiyanstrong", sidePadding = SettingsPadding)
    ValueRow("Version name used for comparison", "v${BuildConfig.VERSION_NAME}", sidePadding = SettingsPadding)
    if (hasUpdates) ValueRow("Update API", "api.github.com/repos/TheMammoth/SaiyanStrong2", sidePadding = SettingsPadding)
}

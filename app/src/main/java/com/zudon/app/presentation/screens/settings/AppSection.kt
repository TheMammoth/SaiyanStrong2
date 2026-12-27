package com.zudon.app.presentation.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zudon.app.BuildConfig
import com.zudon.app.domain.model.AppUpdate
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.presentation.components.ProgressBar
import com.zudon.app.presentation.components.RowLine
import com.zudon.app.presentation.components.SmallButton
import com.zudon.app.presentation.components.ValueRow
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** The same text as PRIVACY_POLICY.md; GitHub Pages serves docs/ of the branch `main`. */
internal const val PRIVACY_URL = "https://themammoth.github.io/ZUDON/privacy.html"

/** The export, the intro, the privacy policy, the licences, the version and its updates. [export] = the first line. */
@Composable
internal fun AppSection(
    onReplayIntro: () -> Unit, onShowOpening: (RecapKind) -> Unit, onOpenPrivacy: () -> Unit, onOpenLicences: () -> Unit,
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
        OpeningExampleRow(onShowOpening)
        RowLine()
        ActionRow("Privacy policy", onOpenPrivacy, hint = "Opens in your browser")
        RowLine()
        ActionRow("Licences", onOpenLicences, hint = "Drawings, fonts and sounds made by other people")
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
private fun OpeningExampleRow(onShow: (RecapKind) -> Unit) =
    Column(Modifier.padding(horizontal = SettingsPadding, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Show me an example", style = ZudonType.Body, color = LocalManga.current.ink)
        Text("The opening before a recap, with example numbers.", style = ZudonType.Small, color = LocalManga.current.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("Week", { onShow(RecapKind.WEEK) }, Modifier.weight(1f))
            SmallButton("Month", { onShow(RecapKind.MONTH) }, Modifier.weight(1f))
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
        Text("You have v${BuildConfig.VERSION_NAME}. The latest is ${update.tagName}.", style = ZudonType.Body, color = colors.ink)
        when (downloadState) {
            is DownloadState.InProgress -> {
                Text("Downloading… ${downloadState.percent}%", style = ZudonType.Body, color = colors.ink)
                ProgressBar(downloadState.percent / 100f, Modifier.fillMaxWidth())
            }
            is DownloadState.Failed -> {
                Text("! ${downloadState.reason}", style = ZudonType.Small, color = colors.redText)
                SmallButton("Retry download", { onDownload(update) }, Modifier.fillMaxWidth(), solid = true)
            }
            else -> SmallButton("Download ${update.tagName}", { onDownload(update) }, Modifier.fillMaxWidth(), solid = true, seed = "download")
        }
    }
}

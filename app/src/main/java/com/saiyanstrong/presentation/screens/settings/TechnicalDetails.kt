package com.saiyanstrong.presentation.screens.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.BuildConfig
import com.saiyanstrong.domain.model.PhoneContent
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.presentation.components.ScreenPreviews
import com.saiyanstrong.presentation.components.ValueRow
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class PhoneContentViewModel @Inject constructor(sessionRepository: SessionRepository) : ViewModel() {
    /** Null while it's being counted. */
    val content: StateFlow<PhoneContent?> = sessionRepository.getPhoneContent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** For reporting a problem, and to compare before and after a restore. Closed until it's tapped. */
@Composable
internal fun TechnicalDetails(hasUpdates: Boolean) {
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
    PhoneContentRows()
    ValueRow("Package", BuildConfig.APPLICATION_ID, sidePadding = SettingsPadding)
    ValueRow("Version name used for comparison", "v${BuildConfig.VERSION_NAME}", sidePadding = SettingsPadding)
    if (hasUpdates) ValueRow("Update API", "api.github.com/repos/TheMammoth/ZUDON", sidePadding = SettingsPadding)
}

@Composable
private fun PhoneContentRows(viewModel: PhoneContentViewModel = hiltViewModel()) {
    val content by viewModel.content.collectAsStateWithLifecycle()
    PhoneContentLines(content)
}

@Composable
private fun PhoneContentLines(content: PhoneContent?) = listOf(
    "Workouts" to content?.workouts,
    "Sets" to content?.sets,
    "Templates" to content?.templates,
    "Programs" to content?.programs,
    "Bodyweight entries" to content?.bodyWeights,
    "Video analyses" to content?.analyses,
    "Power Level" to content?.powerLevel,
).forEach { (name, count) -> ValueRow(name, count?.let { "%,d".format(it) } ?: "…", sidePadding = SettingsPadding) }

@ScreenPreviews
@Composable
private fun PhoneContentPreview() = SaiyanTheme {
    SettingsPanel("technical details") { PhoneContentLines(PhoneContent(214, 4310, 6, 2, 88, 41, 1_234_567)) }
}

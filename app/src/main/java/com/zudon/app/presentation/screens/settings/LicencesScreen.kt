package com.zudon.app.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.zudon.app.domain.model.Licence
import com.zudon.app.domain.repository.LicenceRepository
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.ScreenHeader
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.ZudonSpacing
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** A line break inside a paragraph: the files are made for a wide page. */
private val InnerBreak = Regex("(?<=[^\n-])\n(?=[^\n-])")

@HiltViewModel
class LicencesViewModel @Inject constructor(licenceRepository: LicenceRepository) : ViewModel() {
    val licences: StateFlow<List<Licence>> = flow { emit(licenceRepository.getAll()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun LicencesScreen(onBack: () -> Unit, viewModel: LicencesViewModel = hiltViewModel()) {
    val licences by viewModel.licences.collectAsStateWithLifecycle()
    Scaffold(containerColor = LocalManga.current.paper) { padding -> LicencesContent(licences, onBack, Modifier.padding(padding)) }
}

@Composable
private fun LicencesContent(licences: List<Licence>, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Column(modifier.fillMaxSize().background(colors.paper)) {
        ScreenHeader(title = "Licences", onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = ZudonSpacing.Screen, end = ZudonSpacing.Screen, top = 4.dp, bottom = ZudonSpacing.Section),
            verticalArrangement = Arrangement.spacedBy(ZudonSpacing.Gap)
        ) {
            item(key = "explanation") { Text("Work of other people in this app. Thank you!", style = ZudonType.Body, color = colors.ink) }
            items(licences, key = { it.title }) { licence ->
                MangaPanel("licence ${licence.title}") {
                    Text(licence.title, style = ZudonType.Heading, color = colors.ink)
                    Text(licence.usedFor, style = ZudonType.Small, color = colors.muted)
                    Text(
                        licence.text.replace("\r", "").replace(InnerBreak, " ").trim(), style = ZudonType.Small, color = colors.ink,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun LicencesPreview() = ZudonTheme {
    LicencesContent(listOf(Licence("A font", "The font of titles", "MIT License\n\nCopyright (c) 2026 Somebody\n\nPermission is hereby granted,\nfree of charge")), {})
}

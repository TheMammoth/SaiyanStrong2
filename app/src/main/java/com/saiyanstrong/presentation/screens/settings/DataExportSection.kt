package com.saiyanstrong.presentation.screens.settings

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.saiyanstrong.domain.usecase.ExportTrainingDataUseCase
import com.saiyanstrong.presentation.components.SecondaryButton
import com.saiyanstrong.presentation.theme.Danger
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.DataExportWriter
import com.saiyanstrong.util.SessionShareImageSaver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DataExportState { IDLE, WORKING, FAILED }

@HiltViewModel
class DataExportViewModel @Inject constructor(
    private val exportTrainingDataUseCase: ExportTrainingDataUseCase,
    private val dataExportWriter: DataExportWriter,
    private val shareSaver: SessionShareImageSaver
) : ViewModel() {

    private val _state = MutableStateFlow(DataExportState.IDLE)
    val state: StateFlow<DataExportState> = _state.asStateFlow()

    fun onExport() {
        if (_state.value == DataExportState.WORKING) return
        _state.value = DataExportState.WORKING
        viewModelScope.launch {
            _state.value = try {
                val zip = dataExportWriter.write(exportTrainingDataUseCase.execute())
                shareSaver.shareFile(zip, "application/zip", "SaiyanStrong training data")
                DataExportState.IDLE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DataExport", "Export failed", e)
                DataExportState.FAILED
            }
        }
    }
}

/** Settings → "Export my data". */
@Composable
internal fun DataExportSection(viewModel: DataExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DataExportContent(state, viewModel::onExport)
}

@Composable
private fun DataExportContent(state: DataExportState, onExport: () -> Unit) {
    val isWorking = state == DataExportState.WORKING
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton(
            if (isWorking) "Making the file…" else "Export my data", onClick = onExport, enabled = !isWorking, seed = "export", modifier = Modifier.fillMaxWidth()
        )
        Text(
            "A zip with your sets, bodyweight, video speeds and programs, to open in a spreadsheet. It only goes where you share it. " +
                "It's not a backup: the app can't load it again.",
            style = SaiyanType.Small, color = TextMuted
        )
        if (state == DataExportState.FAILED) Text("Couldn't make the file. Try again.", style = SaiyanType.Small, color = Danger)
    }
}

@PreviewLightDark
@Composable
private fun DataExportPreview() {
    SaiyanTheme { DataExportContent(DataExportState.IDLE, onExport = {}) }
}

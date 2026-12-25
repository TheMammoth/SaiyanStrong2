package com.saiyanstrong.presentation.screens.workout

import androidx.compose.runtime.Stable
import com.saiyanstrong.domain.model.RowInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A row that isn't ticked yet: [key] is its [com.saiyanstrong.domain.model.OpenRow.key]. */
data class RowId(val exerciseId: Int, val key: String)

/**
 * What the user typed in rows that aren't ticked yet, so it's still there after scrolling, closing the exercise or an update.
 * A row reads it once, when it appears, and writes every change. The screen never watches it, so typing redraws only the row.
 */
@Stable
class RowInputs {
    private val _all = MutableStateFlow<Map<RowId, RowInput>>(emptyMap())
    val all: StateFlow<Map<RowId, RowInput>> = _all.asStateFlow()

    operator fun get(id: RowId): RowInput? = _all.value[id]

    operator fun set(id: RowId, input: RowInput?) = _all.update { if (input == null || input == RowInput()) it - id else it + (id to input) }

    fun setAll(inputs: Map<RowId, RowInput>) {
        _all.value = inputs
    }

    fun forget(exerciseId: Int) = _all.update { all -> all.filterKeys { it.exerciseId != exerciseId } }
}

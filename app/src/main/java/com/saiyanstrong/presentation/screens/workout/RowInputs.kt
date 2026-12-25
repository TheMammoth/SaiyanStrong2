package com.saiyanstrong.presentation.screens.workout

import androidx.compose.runtime.Stable
import com.saiyanstrong.domain.model.RowInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A row that isn't ticked yet, see [rowKey]. */
data class RowId(val exerciseId: Int, val key: String)

private const val FREE_ROW = "row "

/** "plan 2" for a row of the template: it keeps its key. "row 0", "row 1" for the free rows below them, from the top. */
internal fun rowKey(plannedKey: Int?, freeIndex: Int): String = if (plannedKey != null) "plan $plannedKey" else "$FREE_ROW$freeIndex"

/**
 * What the user typed in rows that aren't ticked yet, so it's still there after scrolling, closing the exercise or an update.
 * A row reads it once, when it appears, and writes every change. The screen never watches it, so typing redraws only the row.
 */
@Stable
class RowInputs {
    private val _all = MutableStateFlow<Map<RowId, RowInput>>(emptyMap())
    val all: StateFlow<Map<RowId, RowInput>> = _all.asStateFlow()

    operator fun get(id: RowId): RowInput? = _all.value[id]

    operator fun set(id: RowId, input: RowInput) = _all.update { if (input == RowInput()) it - id else it + (id to input) }

    fun setAll(inputs: Map<RowId, RowInput>) {
        _all.value = inputs
    }

    fun forget(exerciseId: Int) = _all.update { all -> all.filterKeys { it.exerciseId != exerciseId } }

    /** See [withoutRow]. */
    fun onRowGone(id: RowId, freeRowsLeft: Int, logged: RowInput?) = _all.update { it.withoutRow(id, freeRowsLeft, logged) }
}

/**
 * [id] was ticked ([logged] = its kg and reps) or swiped away (null). The free rows move up, so the last key goes. The row that
 * takes a ticked one's place starts with its kg and reps, but without its RPE, failure mark and set type.
 */
internal fun Map<RowId, RowInput>.withoutRow(id: RowId, freeRowsLeft: Int, logged: RowInput?): Map<RowId, RowInput> {
    if (!id.key.startsWith(FREE_ROW)) return this - id
    val last = RowId(id.exerciseId, rowKey(null, freeRowsLeft))
    val left = this - last
    return if (logged == null || id == last) left else left + (id to RowInput(kg = logged.kg, reps = logged.reps))
}

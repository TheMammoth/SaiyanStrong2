package com.saiyanstrong.presentation.screens.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga

/** Swipe a set left to delete it (the screen shows an Undo bar for logged sets). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDeleteRow(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // The state keeps its first lambda, but a set's place changes when one above it is deleted.
    val latestOnDelete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) latestOnDelete()
            false // the row leaves the list itself; never stay in the swiped position
        },
        positionalThreshold = { it * 0.35f }
    )
    val isSwiped by remember { derivedStateOf { state.dismissDirection == SwipeToDismissBoxValue.EndToStart } }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            // Only while swiping: the row's box is hand-cut, so this would show at its corners.
            if (isSwiped) {
                val colors = LocalManga.current
                Box(
                    Modifier.fillMaxSize().cutBox("swiped set", Color.Transparent, colors.ink, dashed = true).padding(end = 20.dp),
                    contentAlignment = Alignment.CenterEnd
                ) { Icon(Icons.Default.Close, contentDescription = "Delete", tint = colors.redText) }
            }
        }
    ) { content() }
}

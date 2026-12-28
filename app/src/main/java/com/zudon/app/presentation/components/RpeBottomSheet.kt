package com.zudon.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** 6 to 10 in half steps; null = no RPE. */
private val RPE_ROWS = listOf(listOf(6f, 6.5f, 7f, 7.5f, 8f), listOf(8.5f, 9f, 9.5f, 10f, null))

private fun Float.rpeLabel(): String =
    if (this == this.toInt().toFloat()) "${toInt()}" else "$this"

/** Picks how hard a set was, or nothing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RpeBottomSheet(
    currentRpe: Float?,
    onSelect: (Float?) -> Unit,
    onDismiss: () -> Unit
) = MangaSheet("RPE sheet", onDismiss, rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("How hard was it?", style = ZudonType.Title, color = colors.ink)
        Text("RPE 10: not one rep more. RPE 8: two reps left.", style = ZudonType.Body, color = colors.ink, modifier = Modifier.padding(bottom = 8.dp))
        RPE_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { value -> RpeOption(value, isSelected = value != null && value == currentRpe, Modifier.weight(1f)) { onSelect(value) } }
            }
        }
    }
}

@Composable
private fun RpeOption(value: Float?, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalManga.current
    Box(
        modifier.heightIn(min = 52.dp)
            .cutBox("RPE $value", if (isSelected) colors.ink else colors.panel, colors.ink, dashed = value == null, ink = BoxInk.CLEAN)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        val color = if (isSelected) colors.onInk else colors.ink
        if (value == null) FitText("None", ZudonType.Body, color, centered = true)
        else FitText(value.rpeLabel(), ZudonType.Number.copy(fontSize = 17.sp), color, centered = true)
    }
}

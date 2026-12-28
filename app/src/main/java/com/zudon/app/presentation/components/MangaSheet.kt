package com.zudon.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnPage

private const val SHEET_LINE_DP = 4f

/** A bottom sheet with a hand-cut top edge. The sides and the bottom are flush with the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaSheet(
    seed: String,
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(),
    /** For a sheet that is used during a set, see [CleanBoxes]. */
    isClean: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) = OnPage {
    val colors = LocalManga.current
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState, containerColor = colors.panel, shape = SheetShape(seed),
        dragHandle = {
            Box(
                Modifier.fillMaxWidth().height(32.dp).drawWithCache {
                    val (edge, fill) = cutTop(size.width, density, seed, SHEET_LINE_DP * density)
                    val line = (edge.toEdges(size.width) + fill.toEdges(size.width).reversed()).toPath()
                    onDrawBehind { drawPath(line, colors.ink) }
                },
                contentAlignment = Alignment.Center
            ) { Box(Modifier.size(width = 54.dp, height = 5.dp).background(colors.ink)) }
        },
        content = { if (isClean) CleanBoxes { content() } else content() }
    )
}

/** The line goes to both edges of the screen. */
private fun List<Corner>.toEdges(width: Float) = listOf(Corner(0f, first().y)) + this + Corner(width, last().y)

private data class SheetShape(val seed: String) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (size.width <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        val (edge, _) = cutTop(size.width, density.density, seed, SHEET_LINE_DP * density.density)
        return Outline.Generic((edge.toEdges(size.width) + Corner(size.width, size.height) + Corner(0f, size.height)).toPath())
    }
}

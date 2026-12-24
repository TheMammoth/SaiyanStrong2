package com.saiyanstrong.presentation.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.LocalManga

/** The one main action on a screen: red with a hard shadow. ([SecondaryButton] for the rest.) */
@Composable
fun SaiyanButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    seed: String = "main button",
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalManga.current
    ShadowButton(onClick, fill = colors.red, onFill = colors.onRed, minHeight = 52.dp, seed = seed, modifier = modifier, enabled = enabled, content = content)
}

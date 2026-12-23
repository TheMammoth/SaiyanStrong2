package com.saiyanstrong.presentation.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void

@Composable
fun SaiyanButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    // The one main action on a screen: filled gi orange (see SaiyanKit for the secondary style).
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = GiOrange,
            contentColor = Void,
            disabledContainerColor = ArmorRaised,
            disabledContentColor = TextMuted
        ),
        shape = ButtonShape,
        modifier = modifier.heightIn(min = 52.dp),
        content = content
    )
}

package com.saiyanstrong.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ButtonShape
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.SaiyanGray

// Two-layer border: bright 1dp inner + dim 2dp outer halo = glow on dark backgrounds
fun Modifier.saiyanGlowBorder(color: Color = NeonGreen): Modifier = this
    .border(2.dp, color.copy(alpha = 0.20f), RoundedCornerShape(8.dp))
    .border(1.dp, color, RoundedCornerShape(6.dp))

fun Modifier.scanlineTexture(
    backgroundColor: Color = MatteBlack
): Modifier = this.drawBehind {
    drawRect(backgroundColor)
    val spacing = density * 4f
    var y = 0f
    while (y < size.height) {
        drawLine(
            color = Color.White.copy(alpha = 0.03f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f
        )
        y += spacing
    }
}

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

@Composable
fun WeightKnobButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(SaiyanGray)
            .border(1.dp, NeonGreen, CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = NeonGreen,
            fontWeight = FontWeight.Black,
            fontSize = 13.sp
        )
    }
}

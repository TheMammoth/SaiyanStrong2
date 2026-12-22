package com.saiyanstrong.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import java.io.File

/** One chip per set type; the selected one is lit. */
@Composable
fun SetTypeChips(selected: SetType, onSelect: (SetType) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SetType.entries.forEach { type ->
            val on = type == selected
            Text(
                type.label,
                color = if (on) NeonGreen else Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp, fontWeight = if (on) FontWeight.Black else FontWeight.Normal,
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, if (on) NeonGreen else Color.White.copy(alpha = 0.2f), RoundedCornerShape(50))
                    .clickable { onSelect(type) }
                    .padding(vertical = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** Small set-type tag on a set row ("WORK", "TOP", "WU", "BO"); tap to change. */
@Composable
fun SetTypeChip(type: SetType, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        type.shortLabel,
        color = if (type == SetType.WORK) Color.White.copy(alpha = 0.45f) else PowerAmber,
        fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
        modifier = modifier.clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** Bottom sheet to pick a set type. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetTypeSheet(current: SetType, onSelect: (SetType) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SaiyanGray) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("SET TYPE", color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            SetType.entries.forEach { type ->
                Text(
                    (if (type == current) "▶ " else "   ") + type.label,
                    color = if (type == current) NeonGreen else Color.White,
                    fontSize = 15.sp, fontWeight = if (type == current) FontWeight.Black else FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(type) }.padding(vertical = 12.dp)
                )
            }
        }
    }
}

/** Amber "PR" badge. */
@Composable
fun PrBadge(modifier: Modifier = Modifier) {
    Text(
        "🏆 PR", color = PowerAmber, fontSize = 12.sp, fontWeight = FontWeight.Black,
        modifier = modifier
            .border(1.dp, PowerAmber.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

/** Video-analysis thumbnail on a set row (with a small PR mark); tap opens the result, long-press
 * (when given) opens Duo compare. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnalysisThumbnail(path: String?, isPr: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) {
    Box(
        modifier.size(width = 44.dp, height = 30.dp).clip(RoundedCornerShape(4.dp))
            .border(1.dp, NeonGreen.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        if (path != null) {
            AsyncImage(
                model = File(path), contentDescription = "Video analysis",
                contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()
            )
        }
        Text("▶", color = Color.White, fontSize = 12.sp)
        if (isPr) {
            Text(
                "PR", color = PowerAmber, fontSize = 8.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 2.dp)
            )
        }
    }
}

package com.saiyanstrong.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import java.io.File

/** One chip per set type; the selected one is lit. */

@Composable
fun SetTypeChips(selected: SetType, onSelect: (SetType) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SetType.entries.forEach { type ->
            val on = type == selected
            Text(
                type.label,
                style = SaiyanType.Small,
                color = if (on) colors.onInk else colors.ink,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .background(if (on) colors.ink else colors.panel)
                    .border(2.dp, colors.ink)
                    .clickable { onSelect(type) }
                    .padding(vertical = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** Small set-type tag on a set row ("Work", "Top", "WU", "BO"); tap to change. */
@Composable
fun SetTypeChip(type: SetType, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        type.shortLabel,
        style = SaiyanType.Small,
        color = if (type == SetType.WORK) TextMuted else TextHigh,
        modifier = modifier.clip(ChipShape).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

/** Red "PR" badge. */
@Composable
fun PrBadge(modifier: Modifier = Modifier) {
    Text(
        "PR!", style = SaiyanType.Title.copy(fontSize = 18.sp, lineHeight = 20.sp), color = LocalManga.current.onRed,
        modifier = modifier
            .clip(ChipShape)
            .background(LocalManga.current.red)
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

/** Video-analysis thumbnail on a set row (with a small PR mark); tap opens the result, long-press
 * (when given) opens Duo compare. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnalysisThumbnail(path: String?, isPr: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null) {
    Box(
        modifier.size(width = 48.dp, height = 34.dp).clip(ChipShape)
            .background(ArmorRaised)
            .border(1.dp, TextHigh, ChipShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        if (path != null) {
            AsyncImage(
                model = File(path), contentDescription = "Video analysis",
                contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()
            )
        }
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = TextHigh, modifier = Modifier.size(18.dp))
        if (isPr) {
            Text(
                "PR", style = SaiyanType.Small.copy(fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold), color = LocalManga.current.onRed,
                modifier = Modifier.align(Alignment.TopEnd).background(LocalManga.current.red).padding(horizontal = 3.dp)
            )
        }
    }
}

package com.saiyanstrong.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.KiGold
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void
import java.io.File

/** One chip per set type; the selected one is lit. */

@Composable
fun SetTypeChips(selected: SetType, onSelect: (SetType) -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalSaiyanAccent.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SetType.entries.forEach { type ->
            val on = type == selected
            Text(
                type.label,
                style = SaiyanType.Small,
                color = if (on) Void else TextHigh,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(ChipShape)
                    .background(if (on) accent else ArmorRaised)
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
        color = if (type == SetType.WORK) TextMuted else GiOrange,
        modifier = modifier.clip(ChipShape).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

/** Bottom sheet to pick a set type. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetTypeSheet(current: SetType, onSelect: (SetType) -> Unit, onDismiss: () -> Unit) {
    val accent = LocalSaiyanAccent.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Armor) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("SET TYPE", style = SaiyanType.Title, color = TextHigh, modifier = Modifier.padding(bottom = 8.dp))
            SetType.entries.forEach { type ->
                val on = type == current
                Text(
                    type.label,
                    style = SaiyanType.Body.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
                    color = if (on) accent else TextHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ChipShape)
                        .background(if (on) accent.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onSelect(type) }
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                )
            }
        }
    }
}

/** Gold "PR" badge (gold = an achievement, whatever the stage colour). */
@Composable
fun PrBadge(modifier: Modifier = Modifier) {
    Text(
        "PR!", style = SaiyanType.Title.copy(fontSize = 18.sp, lineHeight = 20.sp), color = Void,
        modifier = modifier
            .clip(ChipShape)
            .background(KiGold)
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
            .border(1.dp, LocalSaiyanAccent.current.copy(alpha = 0.6f), ChipShape)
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
                "PR", style = SaiyanType.Small.copy(fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold), color = Void,
                modifier = Modifier.align(Alignment.TopEnd).background(KiGold).padding(horizontal = 3.dp)
            )
        }
    }
}

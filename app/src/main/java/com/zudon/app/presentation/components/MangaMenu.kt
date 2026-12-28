package com.zudon.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.OnPage
import com.zudon.app.presentation.theme.ZudonType

class MenuEntry(
    val text: String,
    val isChecked: Boolean = false,
    /** Gets the red cross. */
    val isDelete: Boolean = false,
    val onClick: () -> Unit
)

/** The menu of a button or a set number: one line per entry. It closes before the entry does its work. */
@Composable
fun MangaMenu(seed: String, isOpen: Boolean, onDismiss: () -> Unit, entries: () -> List<MenuEntry>) = OnPage {
    val colors = LocalManga.current
    DropdownMenu(
        expanded = isOpen, onDismissRequest = onDismiss, containerColor = Color.Transparent, shadowElevation = 0.dp,
        // Its window cuts off what is outside: no ink, and room for a side that bends out.
        modifier = Modifier.padding(InkSizes.MAX_OUT.dp).cutBox(seed, colors.panel, colors.ink, ink = BoxInk.CLEAN)
    ) {
        entries().forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 4.dp), thickness = 2.dp, color = colors.ink)
            Row(
                Modifier.fillMaxWidth().widthIn(min = 180.dp).heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onDismiss(); entry.onClick() }.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                if (entry.isDelete) Icon(Icons.Default.Close, contentDescription = null, tint = colors.redText, modifier = Modifier.size(22.dp))
                Text(entry.text, style = ZudonType.Body, color = colors.ink, modifier = Modifier.weight(1f))
                if (entry.isChecked) Icon(Icons.Default.Check, contentDescription = "Chosen", tint = colors.ink, modifier = Modifier.size(22.dp))
            }
        }
    }
}

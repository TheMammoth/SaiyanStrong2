package com.saiyanstrong.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.Armor
import com.saiyanstrong.presentation.theme.GiOrange
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.Void

/** A bottom-bar tab: [prefixes] are the routes that belong to it (its own screen and the ones opened from it). */
internal data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val prefixes: List<String> = listOf(route),
) {
    fun owns(currentRoute: String) = prefixes.any { currentRoute.startsWith(it) }
}

internal val TAB_HOME = BottomTab(Screen.Home.route, "Home", Icons.Filled.Home, listOf(Screen.Home.route, "recap", "week"))
internal val TAB_HISTORY = BottomTab(Screen.History.route, "History", Icons.Filled.History)
internal val TAB_WORKOUT = BottomTab(Screen.WorkoutLanding.route, "Workout", Icons.Filled.FitnessCenter)
internal val TAB_EXERCISES = BottomTab(
    Screen.Exercises.route, "Exercises", Icons.Filled.FormatListBulleted,
    listOf(Screen.Exercises.route, "exercise/", "biomechanics")
)
internal val TAB_SETTINGS = BottomTab(Screen.Settings.route, "Settings", Icons.Filled.Settings, listOf(Screen.Settings.route, "coach", "body_measurements", "rom_list"))

/** Home · History · (raised Workout) · Exercises · Settings. */
@Composable
internal fun SaiyanBottomBar(currentRoute: String, onSelect: (BottomTab) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Armor)
            .drawBehind { drawLine(Hairline, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .navigationBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            BarItem(TAB_HOME, TAB_HOME.owns(currentRoute), onSelect, Modifier.weight(1f))
            BarItem(TAB_HISTORY, TAB_HISTORY.owns(currentRoute), onSelect, Modifier.weight(1f))
            WorkoutItem(TAB_WORKOUT.owns(currentRoute), { onSelect(TAB_WORKOUT) }, Modifier.weight(1f))
            BarItem(TAB_EXERCISES, TAB_EXERCISES.owns(currentRoute), onSelect, Modifier.weight(1f))
            BarItem(TAB_SETTINGS, TAB_SETTINGS.owns(currentRoute), onSelect, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BarItem(tab: BottomTab, selected: Boolean, onSelect: (BottomTab) -> Unit, modifier: Modifier) {
    val accent = LocalSaiyanAccent.current
    val color = if (selected) accent else TextMuted
    Column(
        modifier
            .height(64.dp)
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab) { onSelect(tab) },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // A short ki bar above the selected tab's icon.
        Box(Modifier.width(20.dp).height(3.dp).clip(CircleShape).background(if (selected) accent else Armor))
        Spacer(Modifier.height(6.dp))
        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Text(tab.label, style = SaiyanType.Small.copy(fontSize = SaiyanType.Small.fontSize * 0.92f), color = color, maxLines = 1)
    }
}

/** The raised gi-orange Workout button in the middle of the bar. */
@Composable
private fun WorkoutItem(selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    // A Box, not a Column: the raised button must not push the label out of the 64 dp bar.
    Box(
        modifier
            .height(64.dp)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                role = Role.Tab, onClick = onClick
            )
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-18).dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(GiOrange)
                .border(3.dp, Void, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(TAB_WORKOUT.icon, contentDescription = null, tint = Void, modifier = Modifier.size(26.dp))
        }
        Text(
            TAB_WORKOUT.label,
            style = SaiyanType.Small.copy(fontSize = SaiyanType.Small.fontSize * 0.92f),
            color = if (selected) GiOrange else TextMuted,
            maxLines = 1,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
        )
    }
}

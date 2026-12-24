package com.saiyanstrong.presentation.navigation

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.AlwaysNight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.saiyanstrong.presentation.theme.SaiyanType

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

/** The words stop growing here, so five tabs fit next to each other. */
private const val MAX_TAB_FONT_SCALE = 1.1f

/** Home · History · (raised Workout) · Exercises · Settings. Black in both editions. */
@Composable
internal fun SaiyanBottomBar(currentRoute: String, onSelect: (BottomTab) -> Unit) = AlwaysNight {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_TAB_FONT_SCALE))) {
        Box(Modifier.fillMaxWidth().background(LocalManga.current.paper).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                BarItem(TAB_HOME, TAB_HOME.owns(currentRoute), onSelect, Modifier.weight(1f))
                BarItem(TAB_HISTORY, TAB_HISTORY.owns(currentRoute), onSelect, Modifier.weight(1f))
                WorkoutItem(TAB_WORKOUT.owns(currentRoute), { onSelect(TAB_WORKOUT) }, Modifier.weight(1f))
                BarItem(TAB_EXERCISES, TAB_EXERCISES.owns(currentRoute), onSelect, Modifier.weight(1f))
                BarItem(TAB_SETTINGS, TAB_SETTINGS.owns(currentRoute), onSelect, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TabLabel(text: String, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Text(
        text, style = SaiyanType.Small.copy(fontWeight = if (selected) FontWeight.Black else FontWeight.Medium),
        color = if (selected) colors.ink else colors.muted, maxLines = 1, softWrap = false, modifier = modifier
    )
}

@Composable
private fun BarItem(tab: BottomTab, selected: Boolean, onSelect: (BottomTab) -> Unit, modifier: Modifier) {
    val colors = LocalManga.current
    Box(
        modifier
            .height(64.dp)
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab) { onSelect(tab) }
    ) {
        // The open tab has a red line on top.
        if (selected) Box(Modifier.align(Alignment.TopCenter).width(48.dp).height(4.dp).background(colors.red))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(tab.icon, contentDescription = null, tint = if (selected) colors.ink else colors.muted, modifier = Modifier.size(22.dp))
            TabLabel(tab.label, selected)
        }
    }
}

/** The raised red Workout button in the middle of the bar. */
@Composable
private fun WorkoutItem(selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = LocalManga.current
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
                .size(54.dp)
                .rotate(-5f)
                .background(colors.red)
                .border(3.dp, colors.onRed),
            contentAlignment = Alignment.Center
        ) {
            Icon(TAB_WORKOUT.icon, contentDescription = null, tint = colors.onRed, modifier = Modifier.size(26.dp))
        }
        TabLabel(TAB_WORKOUT.label, selected, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
    }
}

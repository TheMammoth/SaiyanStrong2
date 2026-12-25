package com.saiyanstrong.presentation.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.WorkoutSession
import com.saiyanstrong.domain.util.HeroPose
import com.saiyanstrong.domain.util.LiftArt
import com.saiyanstrong.presentation.components.LiftScene
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.components.ScreenHeader
import com.saiyanstrong.presentation.components.SmallButton
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.components.isBigText
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanTheme
import com.saiyanstrong.presentation.theme.SaiyanType
import kotlinx.coroutines.launch
import java.time.YearMonth

/** Below this the shelf scrolls away with the list. */
private const val LOW_SCREEN_DP = 480

@Composable
fun HistoryScreen(
    onSessionClick: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenRecaps: () -> Unit = {},
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryContent(
        items = uiState.items,
        isLoading = uiState.isLoading,
        onSessionClick = onSessionClick,
        onDeleteSession = viewModel::deleteSession,
        onBack = onBack,
        onOpenRecaps = onOpenRecaps
    )
}

@Composable
internal fun HistoryContent(
    items: List<HistoryItem>,
    isLoading: Boolean = false,
    onSessionClick: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenRecaps: () -> Unit = {}
) {
    // Oldest first, as books on a shelf.
    val months = remember(items) { items.filterIsInstance<HistoryItem.MonthHeader>().asReversed() }
    // With big text or the phone on its side there is no room for a shelf that stands still.
    val shelfScrolls = isBigText() || LocalConfiguration.current.screenHeightDp < LOW_SCREEN_DP
    val shelfItems = if (shelfScrolls) 1 else 0
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    // The last months can be too short to reach the top, so a tapped one stays red until the list is moved by hand.
    var picked by remember { mutableStateOf<YearMonth?>(null) }
    LaunchedEffect(isDragged) { if (isDragged) picked = null }
    val monthOfItem = remember(items) {
        var month: YearMonth? = null
        items.map { item -> if (item is HistoryItem.MonthHeader) month = item.month; month }
    }
    val visible by remember(monthOfItem, shelfItems) {
        derivedStateOf { monthOfItem.getOrNull((listState.firstVisibleItemIndex - shelfItems).coerceAtLeast(0)) }
    }
    val shelf = @Composable { modifier: Modifier ->
        MonthShelf(
            months, shown = picked?.takeIf { month -> months.any { it.month == month } } ?: visible, modifier = modifier,
            onPick = { month ->
                picked = month
                val index = items.indexOfFirst { it is HistoryItem.MonthHeader && it.month == month }
                if (index >= 0) scope.launch { listState.scrollToItem(index + shelfItems) }
            }
        )
    }

    // History is a tab, so it has no back arrow ([onBack] is kept for callers).
    Scaffold(containerColor = LocalManga.current.paper) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenHeader(title = "History", actions = { SmallButton("Recaps", onOpenRecaps) })
            if (items.isEmpty()) {
                if (!isLoading) NoWorkouts()
                return@Column
            }
            if (!shelfScrolls) shelf(Modifier.padding(top = 8.dp))
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f), state = listState,
                contentPadding = PaddingValues(bottom = SaiyanSpacing.Section), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (shelfScrolls) item(key = "shelf", contentType = "shelf") { shelf(Modifier.padding(top = 8.dp)) }
                items(
                    items,
                    key = { item ->
                        when (item) {
                            is HistoryItem.MonthHeader -> "month ${item.month}"
                            is HistoryItem.SessionCard -> "session ${item.session.id}"
                        }
                    },
                    contentType = { it::class }
                ) { item ->
                    Column(Modifier.padding(horizontal = SaiyanSpacing.Screen)) {
                        when (item) {
                            is HistoryItem.MonthHeader -> MonthTitle(item)
                            is HistoryItem.SessionCard -> SwipeableHistoryCard(
                                item, onClick = { onSessionClick(item.session.id) }, onDelete = { onDeleteSession(item.session.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoWorkouts() {
    val colors = LocalManga.current
    Column(Modifier.padding(SaiyanSpacing.Screen).fillMaxWidth().cutBox("history", colors.panel, colors.ink, clip = true)) {
        LiftScene(LiftArt(null, HeroPose.DEADLIFT), isPr = false, Modifier.fillMaxWidth().height(190.dp))
        Column(Modifier.fillMaxWidth().background(colors.panel).padding(16.dp)) {
            Text("No workouts yet", style = SaiyanType.Title, color = colors.ink)
            Text("Finish your first workout and it shows up here.", style = SaiyanType.Body, color = colors.muted)
        }
    }
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
internal fun HistoryContentPreview() = SaiyanTheme {
    val now = System.currentTimeMillis()
    HistoryContent(
        items = listOf(
            HistoryItem.MonthHeader(YearMonth.now(), 3, 2, 8500.0),
            HistoryItem.SessionCard(
                WorkoutSession(1, now, 3_480_000, emptyList(), 4250.0, 612, title = "Deadlift night"), chapter = 47, prCount = 2,
                art = LiftArt(null, HeroPose.DEADLIFT), hasVideo = true, programDay = "Week 2 · Day 1"
            ),
            HistoryItem.SessionCard(WorkoutSession(2, now, 3_600_000, emptyList(), 4250.0, 612), chapter = 46, art = LiftArt(null, HeroPose.SQUAT)),
            HistoryItem.MonthHeader(YearMonth.now().minusMonths(1), 2, 1, 4250.0),
        ),
        onSessionClick = {}, onDeleteSession = {}, onBack = {}
    )
}

@PreviewLightDark
@Preview(name = "Big text", fontScale = 1.5f)
@Composable
private fun NoWorkoutsPreview() = SaiyanTheme { HistoryContent(emptyList(), onSessionClick = {}, onDeleteSession = {}, onBack = {}) }

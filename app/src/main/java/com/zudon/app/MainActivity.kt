package com.zudon.app

import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.SystemBars
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.zudon.app.domain.model.RecapKind
import com.zudon.app.util.RecapNotifier
import com.zudon.app.util.rest.RestNotifications

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zudon.app.presentation.components.ExerciseArtBook
import com.zudon.app.presentation.components.LocalExerciseArt
import com.zudon.app.presentation.components.LocalManFigure
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.navigation.NavGraph
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val themeViewModel: com.zudon.app.presentation.theme.ThemeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val activity = this
        val crash = CrashReporter.lastCrash(this)
        if (crash != null) {
            // Show the last crash instead of the normal UI, so it can't re-crash before it's seen.
            setContent {
                ZudonTheme {
                    SystemBars(night = LocalManga.current.isNight)
                    CrashReportScreen(
                        trace = crash,
                        onCopy = { copyToClipboard(activity, crash) },
                        onDismiss = { CrashReporter.clear(activity); activity.recreate() }
                    )
                }
            }
            return
        }
        PendingRecapNavigation.takeFrom(intent)
        PendingWorkoutNavigation.takeFrom(intent)
        setContent {
            val stage by themeViewModel.stage.collectAsStateWithLifecycle()
            val appearance by themeViewModel.appearance.collectAsStateWithLifecycle()
            val drawings by themeViewModel.exerciseDrawings.collectAsStateWithLifecycle()
            val artBook = remember(drawings) { drawings?.let(::ExerciseArtBook) }
            ZudonTheme(stage = stage, appearance = appearance ?: return@setContent) {
                CompositionLocalProvider(LocalExerciseArt provides artBook, LocalManFigure provides themeViewModel.manFigure) { NavGraph() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        PendingRecapNavigation.takeFrom(intent)
        PendingWorkoutNavigation.takeFrom(intent)
    }
}

/** The notification of the rest timer was tapped: the nav graph opens the running workout. */
object PendingWorkoutNavigation {
    var isPending by mutableStateOf(false)

    fun takeFrom(intent: Intent?) {
        if (intent?.getBooleanExtra(RestNotifications.EXTRA_OPEN_WORKOUT, false) != true) return
        isPending = true
        intent.removeExtra(RestNotifications.EXTRA_OPEN_WORKOUT)
    }
}

/** A recap opened from its notification, waiting for the nav graph to show it. */
object PendingRecapNavigation {
    var pending by mutableStateOf<Pair<RecapKind, Long>?>(null)

    fun takeFrom(intent: Intent?) {
        val kind = intent?.getStringExtra(RecapNotifier.EXTRA_KIND)?.let { k -> RecapKind.entries.firstOrNull { it.name == k } } ?: return
        val start = intent.getLongExtra(RecapNotifier.EXTRA_START, -1L).takeIf { it > 0 } ?: return
        pending = kind to start
        intent.removeExtra(RecapNotifier.EXTRA_KIND)
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("crash", text))
}

/** Very plain on purpose: straight boxes and no shared parts, so this page still opens when one of those is what crashed. */
@Composable
private fun CrashReportScreen(trace: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    val colors = LocalManga.current
    Column(
        Modifier.fillMaxSize().background(colors.paper).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("The app crashed. Copy this and send it:", style = ZudonType.Title, color = colors.ink)
        CrashButton("Copy crash", colors.red, colors.onRed, onCopy)
        CrashButton("Dismiss & continue", colors.panel, colors.ink, onDismiss)
        Text(
            trace, fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 19.sp, color = colors.ink,
            modifier = Modifier.fillMaxWidth().background(colors.panel).border(2.dp, colors.ink).padding(12.dp)
        )
    }
}

@Composable
private fun CrashButton(text: String, fill: Color, onFill: Color, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().heightIn(min = 52.dp).background(fill).border(3.dp, LocalManga.current.ink)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center
) { Text(text, style = ZudonType.Heading, color = onFill, textAlign = TextAlign.Center) }

@ScreenPreviews
@Composable
private fun CrashReportPreview() = ZudonTheme {
    CrashReportScreen(
        "Thread: main\nTime: 1760000000000\n\njava.lang.IllegalStateException: Something went wrong\n" +
            "\tat com.zudon.app.presentation.screens.home.HomeScreenKt.HomeScreen(HomeScreen.kt:120)\n".repeat(12), {}, {}
    )
}

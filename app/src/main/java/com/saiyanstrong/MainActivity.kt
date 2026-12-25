package com.saiyanstrong

import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SystemBars
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.util.RecapNotifier
import com.saiyanstrong.util.rest.RestNotifications

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.presentation.components.ExerciseArtBook
import com.saiyanstrong.presentation.components.LocalExerciseArt
import com.saiyanstrong.presentation.navigation.NavGraph
import com.saiyanstrong.presentation.theme.SaiyanTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val themeViewModel: com.saiyanstrong.presentation.theme.ThemeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val activity = this
        val crash = CrashReporter.lastCrash(this)
        if (crash != null) {
            // Show the last crash instead of the normal UI, so it can't re-crash before it's seen.
            setContent {
                SaiyanTheme {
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
            SaiyanTheme(stage = stage, appearance = appearance ?: return@setContent) {
                CompositionLocalProvider(LocalExerciseArt provides artBook) { NavGraph() }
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

@Composable
private fun CrashReportScreen(trace: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
            Text("The app crashed. Copy this and send it:", fontSize = 15.sp, modifier = Modifier.padding(bottom = 12.dp))
            Button(onClick = onCopy, modifier = Modifier.fillMaxWidth()) { Text("COPY CRASH") }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("DISMISS & CONTINUE") }
            Text(
                trace, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = LocalManga.current.ink,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

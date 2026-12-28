package com.zudon.app.presentation.screens.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.MvtSetting
import com.zudon.app.domain.util.MvtLift
import com.zudon.app.presentation.components.RowLine
import com.zudon.app.presentation.components.SegmentedChoice
import com.zudon.app.presentation.components.SwitchRow
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** Seconds that one tap on − or + changes the default rest. */
private const val REST_STEP_SECONDS = 15

@Composable
internal fun TrainingSection(
    defaultRestSeconds: Int, onAdjustDefaultRest: (Int) -> Unit,
    restSounds: Boolean, onRestSounds: (Boolean) -> Unit,
    restVibration: Boolean, onRestVibration: (Boolean) -> Unit,
    dropSound: Boolean, onDropSound: (Boolean) -> Unit,
    openingSound: Boolean, onOpeningSound: (Boolean) -> Unit,
    hasOwnNumberPad: Boolean, onNumberPad: (Boolean) -> Unit,
    recapNotifications: Boolean, onRecapNotifications: (Boolean) -> Unit,
    useFemaleDots: Boolean, onUseFemaleDots: (Boolean) -> Unit,
) {
    SectionHeader("Training")
    SettingsPanel("training") {
        StepRow(
            "Default rest timer", "%d:%02d".format(defaultRestSeconds / 60, defaultRestSeconds % 60),
            onStep = { onAdjustDefaultRest(it * REST_STEP_SECONDS) },
            hint = "$REST_STEP_SECONDS seconds per tap. Used for every exercise unless you set a per-exercise rest timer from the ⋮ menu in a workout."
        )
        RowLine()
        SwitchRow(
            "Rest timer sounds", restSounds, onRestSounds,
            hint = "Plays a tick at 3 s left and a bell when the rest is over. Your music gets quieter while it rings."
        )
        RowLine()
        SwitchRow("Vibrate when the rest is over", restVibration, onRestVibration, hint = "Also with the phone locked or on silent.")
        RowLine()
        SwitchRow("Drop sound", dropSound, onDropSound, hint = "A heavy bar hits the floor when you finish a workout. Bigger with a PR, and with a new level.")
        RowLine()
        SwitchRow("Sound in the opening", openingSound, onOpeningSound, hint = "Pages turn and a heavy bar falls before the recap of a week or month.")
        RowLine()
        Column(Modifier.padding(horizontal = SettingsPadding, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Number pad", style = ZudonType.Body, color = LocalManga.current.ink)
            SegmentedChoice(listOf(true to "ZUDON", false to "Phone"), hasOwnNumberPad, onNumberPad)
            Text("What you type kg and reps with in a workout.", style = ZudonType.Small, color = LocalManga.current.muted)
        }
        RowLine()
        RecapNotificationsRow(recapNotifications, onRecapNotifications)
        RowLine()
        Column(Modifier.padding(horizontal = SettingsPadding, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("DOTS formula", style = ZudonType.Body, color = LocalManga.current.ink)
            SegmentedChoice(listOf(false to "Male", true to "Female"), useFemaleDots, onUseFemaleDots)
            Text(
                "DOTS scores your squat + bench + deadlift total relative to bodyweight.",
                style = ZudonType.Small, color = LocalManga.current.muted
            )
        }
    }
}

/** Asks for notification permission when it's turned on. */
@Composable
private fun RecapNotificationsRow(on: Boolean, onToggle: (Boolean) -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    SwitchRow(
        "Recap notifications", on,
        onChange = { next ->
            onToggle(next)
            if (next && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        hint = "When a new weekly (Monday) or monthly (1st) recap is ready."
    )
}

/** The minimum velocity threshold (MVT) per lift, and learning it from the user's own singles. */
@Composable
internal fun SlowestSpeedSection(settings: Map<MvtLift, MvtSetting>, onChange: (MvtLift, Double) -> Unit, onToggleLearn: (MvtLift) -> Unit) {
    SectionHeader(
        "Slowest speed",
        "The bar speed of a true max (MVT), for the speed-based 1RM. Learning uses your analysed singles logged at RPE 10 when there are any."
    )
    SettingsPanel("slowest speed") {
        MvtLift.entries.forEachIndexed { index, lift ->
            val setting = settings[lift] ?: MvtSetting(lift.defaultMvtMs, false)
            if (index > 0) RowLine()
            StepRow("${lift.label}, m/s", "%.2f".format(setting.mvtMs), onStep = { onChange(lift, it * 0.01) })
            SwitchRow("Learn my ${lift.label.lowercase()}", setting.learn, { onToggleLearn(lift) }, hint = "From singles at RPE 10")
        }
    }
}

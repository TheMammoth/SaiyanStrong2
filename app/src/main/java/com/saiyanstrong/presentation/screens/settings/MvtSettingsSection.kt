package com.saiyanstrong.presentation.screens.settings

import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.MvtSetting
import com.saiyanstrong.domain.util.MvtLift
import com.saiyanstrong.presentation.theme.NeonGreen

/** Settings → TRAINING: the minimum velocity threshold per lift and "Learn my MVT". */
@Composable
internal fun MvtSettingsSection(
    settings: Map<MvtLift, MvtSetting>,
    onChange: (MvtLift, Double) -> Unit,
    onToggleLearn: (MvtLift) -> Unit,
) {
    val muted = TextMuted
    Column(
        Modifier.fillMaxWidth().cutBox("minimum velocity", LocalManga.current.panel, LocalManga.current.ink, 2.dp).padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text("Minimum velocity (speed-based e1RM)", color = muted, fontSize = 13.sp)
        MvtLift.entries.forEach { lift ->
            val setting = settings[lift] ?: MvtSetting(lift.defaultMvtMs, false)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(lift.label, color = TextHigh, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { onChange(lift, -0.01) }) { Text("−", color = NeonGreen, fontWeight = FontWeight.Black) }
                Text("%.2f m/s".format(setting.mvtMs), color = NeonGreen, fontSize = 13.sp)
                TextButton(onClick = { onChange(lift, 0.01) }) { Text("+", color = NeonGreen, fontWeight = FontWeight.Black) }
            }
            Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Learn my MVT (RPE 10 singles)", color = muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { onToggleLearn(lift) }) {
                    Text(if (setting.learn) "ON" else "OFF", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    Text(
        "The bar speed of a true max. Learning uses your analysed singles logged at RPE 10 when there are any.",
        color = TextMuted, fontSize = 13.sp
    )
}

/** Settings → TRAINING: "Recap notifications" ON/OFF (asks for notification permission when turned on). */
@Composable
internal fun RecapNotificationsRow(on: Boolean, onToggle: (Boolean) -> Unit) {
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { }
    Row(
        Modifier.fillMaxWidth().cutBox("recap notifications", LocalManga.current.panel, LocalManga.current.ink, 2.dp)
            .clickable {
                val next = !on
                onToggle(next)
                if (next && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Recap notifications", color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(if (on) "ON" else "OFF", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
    Text("A notification when a new weekly (Monday) or monthly (1st) recap is ready.", color = TextMuted, fontSize = 13.sp)
}

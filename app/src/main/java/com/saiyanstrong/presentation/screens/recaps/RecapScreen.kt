package com.saiyanstrong.presentation.screens.recaps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.saiyanstrong.domain.model.Recap
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.rememberComposeGraphicsLayer
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanGray
import com.saiyanstrong.presentation.theme.TelemetryGreen
import com.saiyanstrong.util.WeightFormatter
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private const val RECAP_CARD_WIDTH_PX = 1080
private const val RECAP_CARD_HEIGHT_PX = 1350

@Composable
fun RecapScreen(onBack: () -> Unit, viewModel: RecapViewModel = hiltViewModel()) {
    val recap by viewModel.recap.collectAsStateWithLifecycle()
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberComposeGraphicsLayer()

    // Offscreen share card (same capture as the session share card): 1.dp == 1px → 1080×1350.
    recap?.let { r ->
        Box(Modifier.size(0.dp).clipToBounds()) {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                Box(
                    Modifier.size(RECAP_CARD_WIDTH_PX.dp, RECAP_CARD_HEIGHT_PX.dp).drawWithContent {
                        graphicsLayer.record(density = this, layoutDirection = layoutDirection, size = IntSize(size.width.toInt(), size.height.toInt())) {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(graphicsLayer)
                    }
                ) { RecapShareCard(r) }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(MatteBlack).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("RECAP", color = PowerAmber, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Text("< BACK", color = NeonGreen, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onBack).padding(8.dp))
        }
        val r = recap
        when {
            r != null -> RecapBody(r) {
                scope.launch {
                    withFrameNanos {}
                    withFrameNanos {}
                    viewModel.onShare(graphicsLayer.toImageBitmap().asAndroidBitmap())
                }
            }
            missing -> Text("This recap isn't available.", color = Color.White, modifier = Modifier.padding(top = 16.dp))
            else -> Text("Loading…", color = Color.White, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

@Composable
private fun RecapBody(r: Recap, onShare: () -> Unit) {
    Text(periodLabel(r.period), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("SESSIONS", r.sessions.toString(), Modifier.weight(1f))
        StatTile("SETS", r.sets.toString(), Modifier.weight(1f))
        StatTile("VOLUME", WeightFormatter.formatVolume(r.volumeKg), Modifier.weight(1f))
        StatTile("PRs", r.prCount.toString(), Modifier.weight(1f))
    }
    Section("POWER LEVEL") {
        Text("+${"%,d".format(r.power.earned)} power · ${"%,d".format(r.power.totalAtEnd)} total", color = Color.White, fontSize = 13.sp)
        if (r.power.stageAtStart != r.power.stage) {
            Text("Evolved: ${r.power.stageAtStart.label} → ${r.power.stage.label}!", color = PowerAmber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Text(powerProgressLabel(r.power), color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(
            progress = { r.power.progress }, color = PowerAmber, trackColor = SaiyanGray,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp)
        )
    }
    if (r.liftBests.isNotEmpty()) Section("BEST e1RM") {
        r.liftBests.forEach { b ->
            val change = b.changeKg?.let { c -> if (c.roundToInt() == 0) " (±0)" else " (%+d)".format(c.roundToInt()) } ?: " (first time)"
            LineRow(b.exerciseName, "${b.e1rmKg.roundToInt()} kg$change")
        }
    }
    Section("SPEED") {
        LineRow(
            "Average speed loss (work sets)",
            r.avgSpeedLoss?.let { "%.0f%% · %d set%s".format(Locale.US, it * 100, r.speedLossSets, if (r.speedLossSets == 1) "" else "s") } ?: "no analysed sets"
        )
        r.fastestReps.forEach { f ->
            Text(f.exerciseName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            Text(
                f.byWeight.joinToString(" · ") { (kg, v) -> "${WeightFormatter.format(kg)} %.2f m/s".format(Locale.US, v) },
                color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontFamily = FontFamily.Monospace
            )
        }
    }
    if (r.milestones.isNotEmpty()) Section("MILESTONES") {
        r.milestones.forEach { LineRow("★ ${it.title}", shortDate(it.atMs)) }
    }
    Spacer(Modifier.height(16.dp))
    SaiyanButton(onClick = onShare, modifier = Modifier.fillMaxWidth()) { Text("SHARE RECAP", fontWeight = FontWeight.Black) }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(SaiyanGray, RoundedCornerShape(6.dp)).padding(8.dp)) {
        Text(label, color = TelemetryGreen, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
        Text(value, color = NeonGreen, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(14.dp))
    Column(
        Modifier.fillMaxWidth().background(SaiyanGray, RoundedCornerShape(6.dp))
            .border(1.dp, NeonGreen.copy(alpha = 0.25f), RoundedCornerShape(6.dp)).padding(12.dp)
    ) {
        Text(title, color = TelemetryGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun LineRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** The recap share card: DBZ scouter style, metric only, no photos — the user's own numbers. */
@Composable
private fun RecapShareCard(r: Recap) {
    Column(Modifier.fillMaxSize().background(MatteBlack).padding(72.dp)) {
        Text("⚡ SAIYAN STRONG", color = PowerAmber, fontSize = 44.sp, fontWeight = FontWeight.Black)
        Text(
            (if (r.period.kind == com.saiyanstrong.domain.model.RecapKind.WEEK) "WEEKLY RECAP" else "MONTHLY RECAP") + " · " + periodLabel(r.period),
            color = Color.White, fontSize = 30.sp, modifier = Modifier.padding(top = 12.dp)
        )
        Spacer(Modifier.height(56.dp))
        Text(WeightFormatter.formatVolume(r.volumeKg), color = NeonGreen, fontSize = 110.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Text("${r.sessions} sessions · ${r.sets} sets · ${r.prCount} PRs", color = Color.White, fontSize = 34.sp)
        Spacer(Modifier.height(48.dp))
        Column(Modifier.fillMaxWidth().border(3.dp, PowerAmber, RoundedCornerShape(16.dp)).padding(36.dp)) {
            Text("POWER LEVEL +${"%,d".format(r.power.earned)}", color = PowerAmber, fontSize = 40.sp, fontWeight = FontWeight.Black)
            Text(powerProgressLabel(r.power), color = Color.White, fontSize = 30.sp, modifier = Modifier.padding(top = 10.dp))
            LinearProgressIndicator(
                progress = { r.power.progress }, color = PowerAmber, trackColor = SaiyanGray,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(18.dp)
            )
        }
        Spacer(Modifier.height(40.dp))
        r.liftBests.take(3).forEach { b ->
            Text("${b.exerciseName}  ${b.e1rmKg.roundToInt()} kg e1RM", color = Color.White, fontSize = 32.sp, modifier = Modifier.padding(vertical = 4.dp))
        }
        r.avgSpeedLoss?.let { Text("Avg speed loss %.0f%%".format(Locale.US, it * 100), color = NeonGreen, fontSize = 32.sp, modifier = Modifier.padding(top = 8.dp)) }
        r.milestones.take(2).forEach { Text("★ ${it.title}", color = PowerAmber, fontSize = 30.sp, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.weight(1f))
        Text("TRACKED WITH SAIYANSTRONG", color = TelemetryGreen, fontSize = 26.sp, fontFamily = FontFamily.Monospace, letterSpacing = 4.sp)
    }
}

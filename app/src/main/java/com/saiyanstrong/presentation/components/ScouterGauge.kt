package com.saiyanstrong.presentation.components

import androidx.compose.foundation.layout.width
import com.saiyanstrong.presentation.theme.LocalManga
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import kotlin.math.cos
import kotlin.math.sin

private const val START_ANGLE = 150f   // gauge opening faces down
private const val SWEEP_MAX   = 240f

/**
 * Arc gauge with a soft glow: the power level reading in the
 * centre, arc sweep = progress toward the next stage.
 * [aura] = false draws no glow (share cards, small uses).
 */
@Composable
fun ScouterGauge(
    powerCurrent: Int,
    stageLabel: String,
    progressToNext: Float,
    modifier: Modifier = Modifier,
    accent: Color = LocalSaiyanAccent.current,
    aura: Boolean = true,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progressToNext.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "gaugeProgress"
    )
    // The aura breathes slowly — the one ambient motion on Home.
    val breath by rememberInfiniteTransition(label = "aura").animateFloat(
        initialValue = 0.75f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "auraBreath"
    )

    val track = LocalManga.current.panel
    val tipColor = LocalManga.current.redText
    Box(modifier = modifier.size(260.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 10.dp.toPx()
            val inset = strokeWidth * 1.8f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val arcTopLeft = Offset(inset, inset)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcSize.width / 2f

            if (aura) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to accent.copy(alpha = 0.30f * breath),
                        0.55f to accent.copy(alpha = 0.12f * breath),
                        1f to Color.Transparent,
                        center = center,
                        radius = size.minDimension / 2f
                    ),
                    radius = size.minDimension / 2f,
                    center = center
                )
            }

            // Radial ticks along the sweep — every 4th is brighter and longer
            repeat(25) { i ->
                val angleRad = Math.toRadians((START_ANGLE + SWEEP_MAX * i / 24f).toDouble())
                val major = i % 4 == 0
                val outer = radius + strokeWidth * if (major) 1.5f else 1.1f
                val inner = radius + strokeWidth * 0.55f
                val dir = Offset(cos(angleRad).toFloat(), sin(angleRad).toFloat())
                drawLine(
                    color = accent.copy(alpha = if (major) 0.55f else 0.2f),
                    start = center + dir * inner,
                    end = center + dir * outer,
                    strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx()
                )
            }

            drawArc(
                color = accent,
                startAngle = START_ANGLE,
                sweepAngle = SWEEP_MAX,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth + 4.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = track,
                startAngle = START_ANGLE,
                sweepAngle = SWEEP_MAX,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val sweep = SWEEP_MAX * animatedProgress
            if (sweep > 0f) {
                drawArc(
                    color = accent,
                    startAngle = START_ANGLE,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                val tipRad = Math.toRadians((START_ANGLE + sweep).toDouble())
                val tip = center + Offset(cos(tipRad).toFloat(), sin(tipRad).toFloat()) * radius
                drawCircle(tipColor, radius = strokeWidth * 0.9f, center = tip)
            }
        }

        Column(Modifier.width(176.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Power level", style = SaiyanType.Small, color = TextMuted)
            FitText("%,d".format(powerCurrent), SaiyanType.Number.copy(fontSize = 40.sp, lineHeight = 44.sp), TextHigh, centered = true)
            FitText(stageLabel.uppercase(), SaiyanType.Title, accent, centered = true)
        }
    }
}

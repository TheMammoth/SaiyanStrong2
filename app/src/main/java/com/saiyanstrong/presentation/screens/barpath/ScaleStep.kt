package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.VideoColors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.SetType
import com.saiyanstrong.presentation.components.RpeBottomSheet
import com.saiyanstrong.presentation.components.SaiyanButton
import com.saiyanstrong.presentation.components.SaiyanChip
import com.saiyanstrong.presentation.components.SetTypeChips
import com.saiyanstrong.presentation.components.StyleChoiceRow
import com.saiyanstrong.presentation.theme.ArmorRaised
import com.saiyanstrong.presentation.theme.ChipShape
import com.saiyanstrong.presentation.theme.DangerRed
import com.saiyanstrong.presentation.theme.Hairline
import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.theme.TextHigh
import com.saiyanstrong.presentation.theme.TextMuted
import com.saiyanstrong.util.barpath.metersPerPixel
import com.saiyanstrong.util.barpath.scaleLabel

/** The confirm screen: the plate outline and size, the weight and the set, then Analyze. [isFix] = "Fix plate size"
 * on a result: only the outline and the plate size, then Done or Cancel. */
@Composable
internal fun ScaleStep(
    uiState: BarPathCaptureUiState,
    isStandalone: Boolean,
    onCircleChanged: (PlateSelectionUi) -> Unit,
    onRetapPlate: (Float, Float) -> Unit,
    /** A new tracked point on the same picture. */
    onTapAgain: (Float, Float) -> Unit,
    onResetCircle: () -> Unit,
    onPlateDiameterChanged: (String) -> Unit,
    onWeightKgChanged: (String) -> Unit,
    onRpeChanged: (Float?) -> Unit,
    onSetTypeSelected: (SetType) -> Unit,
    onStyleSelected: (Long) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
    isFix: Boolean = false,
) {
    var tapAgain by remember { mutableStateOf(false) }
    var showRpeSheet by remember { mutableStateOf(false) }
    val frame = uiState.calibrationFrame
    val circle = uiState.scaleCircle
    val latestCircle by rememberUpdatedState(circle)
    var boxWidthPx by remember { mutableStateOf(1f) }
    var boxHeightPx by remember { mutableStateOf(1f) }
    val plateCm = uiState.plateCm()
    val biggerPlate = remember(uiState.plateCandidates, circle) { circle?.let { biggerPlateBehind(uiState.plateCandidates, it) } }
    val trackedPoint = if (isFix) null else uiState.currentMarks.firstOrNull()?.tap
    val liveScale = if (circle != null && circle.longestVideo > 0f && plateCm != null && plateCm > 0.0) {
        scaleLabel(metersPerPixel(plateDiameterMeters = plateCm / 100.0, diameterPx = circle.longestVideo.toDouble())) +
            (circle.tilt?.let { "\n" + tiltLabel(it.angleDeg) } ?: "")
    } else null

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
        Text(
            if (tapAgain) "Tap the middle of the bar end on the picture."
            else "Confirm the plate: the green outline must sit on its OUTER rim (the biggest plate). " +
                "Tap a dashed circle to pick it, or tap the plate to find it again. " +
                "Drag the dots until it fits all the way round, or drag inside to move it. The longest side sets the scale.",
            color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        if (uiState.isImportedVideo && !isFix) {
            Text(
                "For your next video: $FILMING_LINE", color = TextMuted, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
        if (frame != null) {
            // Everything is in video px; the picture can be smaller (some phones scale 4K frames down).
            val videoWidth = if (uiState.videoWidthPx > 0) uiState.videoWidthPx else frame.width
            val videoHeight = if (uiState.videoHeightPx > 0) uiState.videoHeightPx else frame.height
            val candidates = uiState.plateCandidates
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        // Height-first so a portrait frame is sized to fit inside 460 dp instead of
                        // overflowing onto the fields below.
                        .heightIn(max = 460.dp)
                        .aspectRatio(frame.width.toFloat() / frame.height.toFloat(), matchHeightConstraintsFirst = true)
                        .clipToBounds()
                        .onSizeChanged { size -> boxWidthPx = size.width.toFloat(); boxHeightPx = size.height.toFloat() }
                        .pointerInput(frame, candidates, videoWidth, videoHeight) {
                            detectTapGestures { tap ->
                                val toVideo = videoWidth / boxWidthPx
                                val vx = tap.x * toVideo
                                val vy = tap.y * videoHeight / boxHeightPx
                                if (tapAgain) {
                                    tapAgain = false
                                    onTapAgain(vx, vy)
                                    return@detectTapGestures
                                }
                                val grab = EDGE_GRAB_DP.dp.toPx() * toVideo
                                val picked = candidateRimAt(candidates, vx, vy, grab)
                                if (picked != null) onCircleChanged(candidates[picked]) else onRetapPlate(vx, vy)
                            }
                        }
                        .pointerInput(frame, videoWidth, videoHeight) {
                            var grab: OutlineGrab? = null
                            detectDragGestures(
                                onDragStart = { start ->
                                    val c = latestCircle
                                    val toVideo = videoWidth / boxWidthPx
                                    grab = c?.let {
                                        outlineGrabAt(
                                            it, start.x * toVideo, start.y * videoHeight / boxHeightPx,
                                            EDGE_GRAB_DP.dp.toPx() * toVideo
                                        )
                                    }
                                },
                                onDragEnd = { grab = null },
                                onDragCancel = { grab = null },
                                onDrag = { change, delta ->
                                    val c = latestCircle
                                    val g = grab
                                    if (c != null && g != null) {
                                        change.consume()
                                        val sx = videoWidth / boxWidthPx
                                        val sy = videoHeight / boxHeightPx
                                        onCircleChanged(
                                            dragOutline(c, g, change.position.x * sx, change.position.y * sy, delta.x * sx, delta.y * sy)
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    Image(bitmap = frame.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
                    Canvas(Modifier.fillMaxSize()) {
                        val sx = size.width / videoWidth
                        val sy = size.height / videoHeight
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx()))
                        candidates.forEach { cand ->
                            val at = Offset(cand.centerXVideo * sx, cand.centerYVideo * sy)
                            val oval = Size(cand.diameterVideo * sx, cand.heightVideo * sy)
                            rotate(cand.rotationDeg, pivot = at) {
                                drawOval(
                                    VideoColors.Muted, topLeft = Offset(at.x - oval.width / 2f, at.y - oval.height / 2f), size = oval,
                                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
                                )
                            }
                        }
                        trackedPoint?.let {
                            val at = Offset(it.xPx * sx, it.yPx * sy)
                            val arm = 7.dp.toPx()
                            drawLine(VideoColors.Red, at - Offset(arm, 0f), at + Offset(arm, 0f), strokeWidth = 2.dp.toPx())
                            drawLine(VideoColors.Red, at - Offset(0f, arm), at + Offset(0f, arm), strokeWidth = 2.dp.toPx())
                        }
                        if (circle != null) {
                            val center = Offset(circle.centerXVideo * sx, circle.centerYVideo * sy)
                            val rx = circle.diameterVideo / 2f * sx
                            val ry = circle.heightVideo / 2f * sy
                            rotate(circle.rotationDeg, pivot = center) {
                                drawOval(
                                    VideoColors.Gold, topLeft = Offset(center.x - rx, center.y - ry), size = Size(2 * rx, 2 * ry),
                                    style = Stroke(width = 3.dp.toPx())
                                )
                                // The longest diameter is the scale.
                                val half = if (circle.diameterVideo >= circle.heightVideo) Offset(rx, 0f) else Offset(0f, ry)
                                drawLine(
                                    VideoColors.Gold.copy(alpha = 0.6f), center - half, center + half,
                                    strokeWidth = 1.5.dp.toPx()
                                )
                                val handle = 9.dp.toPx()
                                drawCircle(VideoColors.Gold, radius = handle, center = Offset(center.x - rx, center.y))
                                drawCircle(VideoColors.Gold, radius = handle, center = Offset(center.x + rx, center.y))
                                drawCircle(VideoColors.Orange, radius = handle * 0.8f, center = Offset(center.x, center.y - ry))
                                drawCircle(VideoColors.Orange, radius = handle * 0.8f, center = Offset(center.x, center.y + ry))
                            }
                        }
                    }
                    if (circle != null) {
                        PlateSizeTag(
                            plateCm?.let { "${uiState.plateDiameterCm.trim()} cm" } ?: "Size?",
                            Offset(circle.centerXVideo * boxWidthPx / videoWidth, circle.centerYVideo * boxHeightPx / videoHeight),
                            circle.longestVideo / 2f * boxHeightPx / videoHeight
                        )
                    }
                    liveScale?.let {
                        Text(
                            it, color = TextMuted, fontSize = 13.sp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            if (circle != null && !circle.found) PlateNote("I couldn't find the plate. Drag the line onto the outside edge.")
            if (biggerPlate != null) {
                PlateNote("There's a bigger plate behind this one.", "Use the bigger one") { onCircleChanged(biggerPlate) }
            }
            if (trackedPoint != null && circle != null && !tapAgain && isTapOffCentre(trackedPoint, circle)) {
                PlateNote("Tap closer to the middle of the bar end, the plate can turn during the lift.", "Tap again") { tapAgain = true }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isFix) OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text("◀ Other frame", fontSize = 13.sp)
                }
                OutlinedButton(onClick = onResetCircle, modifier = Modifier.weight(1f)) {
                    Text("Reset outline", fontSize = 13.sp)
                }
            }
        }

        if (isFix && frame == null && uiState.errorMessage == null) PlateNote("Loading the picture…")

        Spacer(Modifier.height(12.dp))

        Text("Plate size", style = SaiyanType.Heading, color = TextHigh)
        Text(
            "Bumpers and 20/25 kg plates are 45 cm. Steel plates: 15 kg 40 cm, 10 kg 32.5 cm, 5 kg 23 cm.",
            style = SaiyanType.Small, color = TextMuted
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PLATE_PRESETS_CM.forEach { cm ->
                SaiyanChip(
                    text = "$cm cm",
                    selected = plateCm == cm.toDouble(),
                    onClick = { onPlateDiameterChanged(cm) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = uiState.plateDiameterCm,
            onValueChange = onPlateDiameterChanged,
            label = { Text("Other size (cm)", style = SaiyanType.Small) },
            singleLine = true,
            textStyle = SaiyanType.Body,
            shape = ChipShape,
            colors = saiyanFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (isFix) {
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBack, enabled = !uiState.isFixingScale, modifier = Modifier.weight(1f)) { Text("Cancel") }
                SaiyanButton(onClick = onConfirm, enabled = !uiState.isFixingScale && frame != null, modifier = Modifier.weight(1f)) {
                    Text(if (uiState.isFixingScale) "Working…" else "Done", fontWeight = FontWeight.Black)
                }
            }
            uiState.errorMessage?.let {
                Text(it, color = DangerRed, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            }
            return@Column
        }

        if (isStandalone) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = uiState.weightKgInput,
                onValueChange = onWeightKgChanged,
                label = { Text("Weight lifted (kg)", style = SaiyanType.Small) },
                singleLine = true,
                textStyle = SaiyanType.Body,
                shape = ChipShape,
                colors = saiyanFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            // Optional — only used by the Coach summary (speed vs how hard it felt).
            OutlinedButton(onClick = { showRpeSheet = true }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    uiState.rpe?.let { "RPE ${formatRpe(it)}" } ?: "+ RPE (optional)",
                    fontSize = 13.sp, color = if (uiState.rpe != null) NeonGreen else TextMuted
                )
            }
            if (showRpeSheet) {
                RpeBottomSheet(
                    currentRpe = uiState.rpe,
                    onSelect = { onRpeChanged(it); showRpeSheet = false },
                    onDismiss = { showRpeSheet = false }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Set type", style = SaiyanType.Heading, color = TextHigh)
        Spacer(Modifier.height(6.dp))
        SetTypeChips(selected = uiState.setType, onSelect = onSetTypeSelected)

        if (isStandalone && uiState.liftStyles.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Style", style = SaiyanType.Heading, color = TextHigh)
            Spacer(Modifier.height(6.dp))
            StyleChoiceRow(uiState.liftStyles, uiState.styleChoice, onStyleSelected)
        }

        Spacer(Modifier.height(12.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SaiyanButton(onClick = onConfirm, modifier = Modifier.weight(1f)) {
                Text("Analyze", fontWeight = FontWeight.Black)
            }
        }
        Text(PRIVACY_NOTE, color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))

        uiState.errorMessage?.let {
            Text(it, color = DangerRed, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** A note about the outline, with what to do about it. */
@Composable
private fun PlateNote(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(text, style = SaiyanType.Small, color = PowerAmber)
        if (action != null) OutlinedButton(onClick = onAction) { Text(action, fontSize = 13.sp) }
    }
}

/** The plate size on top of the outline (below it when there's no room), kept inside the picture. All in box px. */
@Composable
private fun PlateSizeTag(text: String, center: Offset, radius: Float) {
    Text(
        text, color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Black,
        modifier = Modifier
            .layout { measurable, constraints ->
                val tag = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val gap = 12.dp.roundToPx()
                val above = (center.y - radius).toInt() - gap - tag.height
                val y = if (above >= 0) above else (center.y + radius).toInt() + gap
                val x = center.x.toInt() - tag.width / 2
                layout(constraints.maxWidth, constraints.maxHeight) {
                    tag.place(
                        x.coerceIn(0, (constraints.maxWidth - tag.width).coerceAtLeast(0)),
                        y.coerceIn(0, (constraints.maxHeight - tag.height).coerceAtLeast(0))
                    )
                }
            }
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** Common plate diameters (cm): bumpers and 20/25 kg plates, then steel 15 / 10 / 5 kg. */
private val PLATE_PRESETS_CM = listOf("45", "40", "32.5", "23")

@Composable
private fun saiyanFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalSaiyanAccent.current,
    unfocusedBorderColor = Hairline,
    focusedTextColor = TextHigh,
    unfocusedTextColor = TextHigh,
    focusedContainerColor = ArmorRaised,
    unfocusedContainerColor = ArmorRaised,
    focusedLabelColor = LocalSaiyanAccent.current,
    unfocusedLabelColor = TextMuted,
    cursorColor = LocalSaiyanAccent.current
)

/** How close (dp) to the circle's edge a drag must start to resize it. */
private const val EDGE_GRAB_DP = 28

/** "8" / "8.5" — RPE as logged elsewhere in the app. */
private fun formatRpe(rpe: Float): String = if (rpe % 1f == 0f) rpe.toInt().toString() else rpe.toString()

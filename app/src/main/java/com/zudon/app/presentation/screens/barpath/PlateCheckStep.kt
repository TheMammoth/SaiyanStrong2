package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.PlateTilt
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.util.PlateTiltCalculator
import com.zudon.app.presentation.components.BoxInk
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.presentation.theme.VideoColors
import com.zudon.app.util.barpath.BiggestPlate
import com.zudon.app.util.barpath.PlateLine
import com.zudon.app.util.barpath.PlateOutline
import com.zudon.app.util.barpath.PlateWarning
import kotlin.math.roundToInt

/**
 * "Is the line on the biggest plate?": the plate on pictures from the clip, its real size, the weight and the set.
 * [isFix] = "Fix plate size" on a result: only the pictures and the plate size, then Done or Cancel.
 */
@Composable
internal fun PlateCheckStep(
    uiState: BarPathCaptureUiState,
    isStandalone: Boolean,
    isFix: Boolean,
    onPictureTap: (atMs: Long, videoX: Float, videoY: Float) -> Unit,
    onRemoveTap: (atMs: Long) -> Unit,
    onOutlineByHand: (atMs: Long, PlateSelectionUi) -> Unit,
    onLineIsRight: () -> Unit,
    onPlateDiameterChanged: (String) -> Unit,
    onChangeLift: () -> Unit,
    onWeightKgChanged: (String) -> Unit,
    onRpeChanged: (Float?) -> Unit,
    onSetTypeSelected: (SetType) -> Unit,
    onStyleSelected: (Long) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalManga.current
    val check = uiState.plateCheck
    var openAtMs by remember { mutableStateOf<Long?>(null) }
    val open = check?.pictures?.firstOrNull { it.atMs == openAtMs }
    if (open != null) {
        PlatePictureEditor(
            picture = open, isAsked = open.atMs == check.askAtMs,
            videoWidthPx = uiState.videoWidthPx, videoHeightPx = uiState.videoHeightPx,
            isChecking = uiState.isCheckingPlate, message = uiState.errorMessage,
            canRemoveTap = open.tap != null && check.followed.tapped.size > 1,
            onTap = { x, y -> onPictureTap(open.atMs, x, y) },
            onRemoveTap = { onRemoveTap(open.atMs); openAtMs = null },
            onUseLine = { onOutlineByHand(open.atMs, it) },
            onClose = { openAtMs = null }
        )
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Is the line on the biggest plate?", style = ZudonType.Title, color = colors.ink)
        if (check != null) {
            Text("If not, tap that picture.", style = ZudonType.Body, color = colors.muted)
            PlatePictures(check, uiState.videoWidthPx, uiState.videoHeightPx, onOpen = { openAtMs = it })
            // Once answered the app doesn't come back to it; a plate that is cut off is always said.
            check.warning?.takeIf { it == PlateWarning.OUT_OF_PICTURE || check.askAtMs != null }
                ?.let { WarningBox(warningText(it), "plate warning") }
            cameraAngleNote(check.selection.tilt)?.let { WarningBox(it, "camera angle") }
            if (check.askAtMs != null) SecondaryButton("The line is right", onLineIsRight, Modifier.fillMaxWidth(), enabled = !uiState.isCheckingPlate)
        }
        if (check == null && uiState.errorMessage == null || uiState.isCheckingPlate) {
            Text(if (check == null) "Loading the pictures…" else "Checking the size…", style = ZudonType.Body, color = colors.muted)
        }

        PlateSizeFields(uiState.plateDiameterCm, uiState.plateCm(), onPlateDiameterChanged)
        if (!isFix) {
            if (isStandalone) {
                LiftFields(uiState.liftName, uiState.weightKgInput, uiState.rpe, onChangeLift, onWeightKgChanged, onRpeChanged)
            }
            SetFields(
                uiState.setType, if (isStandalone) uiState.liftStyles else emptyList(), uiState.styleChoice, onSetTypeSelected, onStyleSelected
            )
        }

        uiState.errorMessage?.let { WarningBox(it, "plate error") }
        val ready = check != null && !uiState.isCheckingPlate && !uiState.isFixingScale
        if (isFix) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton("Cancel", onBack, Modifier.weight(1f), enabled = !uiState.isFixingScale)
                MangaButton(if (uiState.isFixingScale) "Working…" else "Done", onConfirm, Modifier.weight(1f), enabled = ready)
            }
        } else {
            MangaButton("Analyse", onConfirm, Modifier.fillMaxWidth(), enabled = ready)
            SecondaryButton("Back to the video", onBack, Modifier.fillMaxWidth())
            if (uiState.isImportedVideo) Text("For your next video: $FILMING_LINE", style = ZudonType.Small, color = colors.muted)
            Text(PRIVACY_NOTE, style = ZudonType.Small, color = colors.muted)
        }
    }
}

/** Three pictures next to each other; more (every extra tap is one) can be scrolled. */
@Composable
private fun PlatePictures(check: PlateCheckUi, videoWidthPx: Int, videoHeightPx: Int, onOpen: (atMs: Long) -> Unit) {
    val fits = check.pictures.size <= 3
    Row(
        Modifier.fillMaxWidth().then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState())),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        check.pictures.forEach { picture ->
            PlatePictureCard(
                picture, videoWidthPx, videoHeightPx, isAsked = picture.atMs == check.askAtMs,
                modifier = if (fits) Modifier.weight(1f) else Modifier.width(120.dp), onClick = { onOpen(picture.atMs) }
            )
        }
    }
}

/** The part of the picture around the plate. */
@Composable
private fun PlatePictureCard(
    picture: PlatePicture, videoWidthPx: Int, videoHeightPx: Int, isAsked: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    val colors = LocalManga.current
    val image = remember(picture.image) { picture.image.asImageBitmap() }
    Column(modifier.clickable(role = Role.Button, onClickLabel = "Open the picture", onClick = onClick), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1f).cutBox(
                "plate ${picture.atMs}", VideoColors.Dark, if (isAsked) colors.redText else colors.ink, if (isAsked) 5.dp else 3.dp, clip = true,
                ink = BoxInk.CLEAN
            )
        ) {
            if (videoWidthPx > 0) {
                val zoom = size.width / (2 * AROUND_PLATE * picture.outline.radius.toFloat())
                val whole = FittedRect(
                    size.width / 2 - picture.outline.x.toFloat() * zoom, size.height / 2 - picture.outline.y.toFloat() * zoom,
                    videoWidthPx * zoom, videoHeightPx * zoom
                )
                drawPicture(image, whole)
                drawPlateOutline(picture.outline, whole, videoWidthPx, videoHeightPx, colors.redText)
            }
        }
        Text(picture.label, style = ZudonType.Small.copy(fontWeight = FontWeight.Bold), color = colors.ink)
        if (isAsked) Text("! Not sure", style = ZudonType.Small, color = colors.redText)
    }
}

private fun warningText(warning: PlateWarning): String = when (warning) {
    PlateWarning.OUT_OF_PICTURE -> "The whole plate must be in the picture."
    PlateWarning.HIDDEN -> "Something is in front of the plate. $DRAG_THE_LINE"
    PlateWarning.UNSURE -> "Not sure about the size. $DRAG_THE_LINE"
} + " You can go on, but the numbers are then marked \"est.\"."

/** The camera was too far off the side; null = fine, or the angle isn't known. Only a note: the plate itself is not unsure. */
internal fun cameraAngleNote(tilt: PlateTilt?): String? = tilt?.angleDeg?.takeIf { it > PlateTiltCalculator.TOO_FAR_OFF_ABOVE_DEG }?.let {
    "The camera is about ${it.roundToInt()}° off the side. Move the phone more to the side next time. The numbers are only estimates."
}

internal const val DRAG_THE_LINE = "Drag the line to the edge of the biggest plate."

/** Half the side of a picture card, in plate radii. */
private const val AROUND_PLATE = 1.6f

@Preview(name = "Small phone", widthDp = 320)
@Preview(name = "Big text", widthDp = 360, fontScale = 1.5f)
@Preview(name = "On its side", widthDp = 640, heightDp = 320)
@Composable
private fun PlateCheckStepPreview() {
    val image = remember { Bitmap.createBitmap(72, 128, Bitmap.Config.ARGB_8888) }
    val outline = PlateOutline(360.0, 700.0, 180.0, 176.0)
    val pictures = listOf("Your tap", "Lowest point", "Highest point").mapIndexed { i, label ->
        PlatePicture(i.toLong(), image, label, outline, score = 1.0 - i / 10.0, tap = null)
    }
    val check = PlateCheckUi(
        pictures, FollowedPlate(emptyList(), foundAtEveryTap = true), BiggestPlate(0.0, 0.0, 180.0, 176.0, 0.0, 0.8, partHidden = true),
        line = PlateLine(1.0, 0.0, 0.0), warning = PlateWarning.UNSURE, askAtMs = 2L
    )
    AlwaysNight {
        PlateCheckStep(
            BarPathCaptureUiState(plateCheck = check, videoWidthPx = 720, videoHeightPx = 1280, liftName = "Bench Press (Barbell)"),
            isStandalone = true, isFix = false,
            onPictureTap = { _, _, _ -> }, onRemoveTap = {}, onOutlineByHand = { _, _ -> }, onLineIsRight = {}, onPlateDiameterChanged = {},
            onChangeLift = {}, onWeightKgChanged = {}, onRpeChanged = {}, onSetTypeSelected = {}, onStyleSelected = {}, onConfirm = {}, onBack = {}
        )
    }
}

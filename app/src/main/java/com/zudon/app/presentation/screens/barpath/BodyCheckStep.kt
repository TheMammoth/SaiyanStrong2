package com.zudon.app.presentation.screens.barpath

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.BodyPoint
import com.zudon.app.domain.model.BodyProfile
import com.zudon.app.domain.model.FilmKind
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.SetType
import com.zudon.app.domain.util.KnownArm
import com.zudon.app.presentation.components.MangaButton
import com.zudon.app.presentation.components.MangaTextField
import com.zudon.app.presentation.components.SecondaryButton
import com.zudon.app.presentation.theme.AlwaysNight
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType

/** "Is this right?" of a pull-up, a chin-up or a dip: the arm that sets the scale, the grip width, the weight and the set. */
@Composable
internal fun BodyCheckStep(
    uiState: BarPathCaptureUiState,
    kind: FilmKind,
    isStandalone: Boolean,
    /** The style of this set; null = none. */
    style: LiftStyle?,
    onArmChanged: (String) -> Unit,
    onSaveGrip: () -> Unit,
    onChangeLift: () -> Unit,
    onWeightKgChanged: (String) -> Unit,
    onRpeChanged: (Float?) -> Unit,
    onSetTypeSelected: (SetType) -> Unit,
    onStyleSelected: (Long) -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalManga.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Is this right?", style = ZudonType.Title, color = colors.ink)
        Text("The red line is your arm. It sets the scale.", style = ZudonType.Body, color = colors.muted)
        uiState.bodyTaps?.let { TapsPicture(it, uiState.bodyCheck.known?.body?.armCm, uiState.videoWidthPx, uiState.videoHeightPx) }
        ArmField(uiState.bodyCheck, onArmChanged)
        uiState.tappedGripCm()?.let { GripWidth(it, style, onSaveGrip) }
        if (isStandalone) LiftFields(
            uiState.liftName, uiState.weightKgInput, uiState.rpe, onChangeLift, onWeightKgChanged, onRpeChanged, weightLabel = "Weight with your body (kg)"
        )
        SetFields(uiState.setType, if (isStandalone) uiState.liftStyles else emptyList(), uiState.styleChoice, onSetTypeSelected, onStyleSelected)
        uiState.errorMessage?.let { WarningBox(it, "body error") }
        MangaButton("Analyse", onConfirm, Modifier.fillMaxWidth(), enabled = !uiState.isChangingLift)
        SecondaryButton("Back to the video", onBack, Modifier.fillMaxWidth())
        Text("All numbers say \"est.\", because the arm is the ruler and not a plate.", style = ZudonType.Small, color = colors.muted)
        if (uiState.isImportedVideo) Text("For your next video: ${filmingLine(kind)}", style = ZudonType.Small, color = colors.muted)
        Text(PRIVACY_NOTE, style = ZudonType.Small, color = colors.muted)
    }
}

/** The still picture with the points on it. */
@Composable
private fun TapsPicture(taps: BodyTaps, armCm: Double?, videoWidthPx: Int, videoHeightPx: Int) {
    val image = remember(taps.picture) { taps.picture?.asImageBitmap() } ?: return
    val measurer = rememberTextMeasurer()
    val names = taps.points.indices.joinToString { BodyWords.pointName(it).lowercase() }
    Canvas(
        Modifier.fillMaxWidth().height(320.dp).pictureFrame().clipToBounds()
            .semantics { contentDescription = "Your picture with the taps: $names" }
    ) {
        if (videoWidthPx <= 0 || videoHeightPx <= 0) return@Canvas
        val rect = computeFittedVideoRect(size.width, size.height, videoWidthPx, videoHeightPx)
        drawPicture(image, rect)
        drawBodyPoints(taps.points, patternPx(taps.points, armCm), rect, videoWidthPx, videoHeightPx, measurer)
    }
}

@Composable
private fun ArmField(check: BodyCheckUi, onArmChanged: (String) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val known = check.known
    MangaTextField(
        check.armInput, onArmChanged, Modifier.fillMaxWidth(), label = "Arm, shoulder to bar (cm)",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
    val source = when {
        known == null -> "The app doesn't know your height, so type it in. Measure from the joint of your shoulder to the bar in your hand."
        !check.isArmFromMeasurements -> "Only for this video."
        known.isMeasured -> "From your body measurements."
        else -> "Estimated from your height. Measure your arms once in Settings."
    }
    Text(source, style = ZudonType.Small, color = LocalManga.current.muted)
}

@Composable
private fun GripWidth(gripCm: Int, style: LiftStyle?, onSave: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val colors = LocalManga.current
    Text("Grip width in the video ≈ $gripCm cm", style = ZudonType.Heading, color = colors.ink)
    when {
        style == null -> Unit
        style.gripWidthCm == gripCm.toDouble() -> Text("Saved in \"${style.name}\".", style = ZudonType.Small, color = colors.muted)
        else -> SecondaryButton("Save it in \"${style.name}\"", onSave, Modifier.fillMaxWidth(), seed = "save grip")
    }
}

@Preview(name = "Small phone", widthDp = 320, heightDp = 1300)
@Preview(name = "Big text", widthDp = 360, heightDp = 1700, fontScale = 1.5f)
@Preview(name = "On its side", widthDp = 640, heightDp = 1200)
@Composable
private fun BodyCheckStepPreview() = AlwaysNight {
    val picture = remember { Bitmap.createBitmap(72, 128, Bitmap.Config.ARGB_8888) }
    val taps = BodyTaps(
        picture, 0L, points = listOf(BodyPoint(200.0, 200.0), BodyPoint(290.0, 480.0), BodyPoint(360.0, 800.0), BodyPoint(500.0, 200.0))
    )
    BodyCheckStep(
        BarPathCaptureUiState(
            filmKind = FilmKind.PULL_UP, bodyTaps = taps, videoWidthPx = 720, videoHeightPx = 1280, liftName = "Pull-Up", weightKgInput = "110",
            bodyCheck = BodyCheckUi().with(KnownArm.of(BodyProfile(0, heightCm = 180.0)))
        ),
        FilmKind.PULL_UP, isStandalone = true, style = LiftStyle(id = 721, exerciseId = 72, name = "Normal"),
        onArmChanged = {}, onSaveGrip = {}, onChangeLift = {}, onWeightKgChanged = {}, onRpeChanged = {}, onSetTypeSelected = {}, onStyleSelected = {},
        onConfirm = {}, onBack = {}
    )
}

package com.zudon.app.presentation.screens.body

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.zudon.app.domain.model.Appearance
import com.zudon.app.domain.util.BodyField
import com.zudon.app.presentation.components.FrameRoom
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.clipDrawing
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.components.shapePaths
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme

/**
 * Shows where the tape goes for [field], again and again while the page is in front. With "Moving panels" or the phone's
 * animations off: one picture with the tape out. Decoration: the instruction says the same. [field] has to have a [tapePlaceOf].
 */
@Composable
internal fun TapeDrawing(field: BodyField, modifier: Modifier = Modifier) {
    val place = tapePlaceOf(field) ?: return
    val colors = LocalManga.current
    val isMoving = LocalAppearance.current.movingPanels && ValueAnimator.areAnimatorsEnabled()
    // Only read while drawing, so the page around it isn't built again.
    var seconds by remember(field, isMoving) { mutableFloatStateOf(if (isMoving) 0f else TAPE_STILL_SECONDS) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (isMoving) LaunchedEffect(field, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val before = seconds
            val startNanos = withFrameNanos { it }
            while (true) withFrameNanos { seconds = before + (it - startNanos) / 1_000_000_000f }
        }
    }
    Spacer(
        modifier.cutBox("tape drawing", colors.panel, colors.ink, 4.dp, clip = true, inkRoom = InkRoom(vertical = 4.dp)).clipDrawing().drawWithCache {
            val painter = TapePainter(place, colors, shapePaths(FrontFigure), room = minOf(FrameRoom.toPx(), size.minDimension / 6))
            onDrawBehind { painter.draw(this, seconds) }
        }
    )
}

@PreviewLightDark
@Composable
private fun AllTapeDrawingsPreview() = ZudonTheme(appearance = Appearance(movingPanels = false)) {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BodyField.entries.filter { tapePlaceOf(it) != null }.forEach { TapeDrawing(it, Modifier.fillMaxWidth().aspectRatio(1 / 0.72f)) }
    }
}

package com.zudon.app.presentation.components

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.zudon.app.R
import com.zudon.app.domain.util.LiftArt
import com.zudon.app.domain.util.MotionTiming
import com.zudon.app.presentation.theme.LocalAppearance
import com.zudon.app.presentation.theme.LocalManga

private val MaxPanel = 340.dp
/** After a pause he goes on from where he was. */
private const val LONGEST_STEP = 0.05f

/** Off with "Moving panels" or with the phone's animations. */
@Composable
fun panelsMove(): Boolean = LocalAppearance.current.movingPanels && ValueAnimator.areAnimatorsEnabled()

/**
 * The big picture on the page of an exercise: the man does it, again and again, while the page is in front. [scene] null =
 * still loading, broken, or nothing may move: the still picture in the same panel. [seconds] = how long he has moved since the
 * page was opened; it belongs to the page, so the sound word comes only once. Decoration: no content description.
 */
@Composable
fun MovingPanel(art: LiftArt, scene: MotionScene?, seconds: MutableFloatState, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val book = LocalExerciseArt.current
    if (book != null && book.layersOf(art, null) == null) {
        // Not one of the app's exercises, and no pose fits: the plate.
        ExercisePicture(art, modifier.fillMaxWidth().height(190.dp).cutBox("exercise ${art.exerciseId} picture", colors.panel, colors.ink, clip = true))
        return
    }
    val hasWords = LocalAppearance.current.soundWords
    val context = LocalContext.current
    val typeface = remember(context) { runCatching { ResourcesCompat.getFont(context, R.font.potta_one) }.getOrNull() }
    val moment = remember(scene) {
        mutableStateOf(scene?.let { MotionTiming.at(it.motion, Snapshot.withoutReadObservation { seconds.floatValue }) })
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (scene != null) LaunchedEffect(scene, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var before = withFrameNanos { it }
            while (true) withFrameNanos { now ->
                seconds.floatValue += minOf(LONGEST_STEP, (now - before) / 1_000_000_000f)
                before = now
                moment.value = MotionTiming.at(scene.motion, seconds.floatValue)
            }
        }
    }
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Spacer(Modifier.widthIn(max = MaxPanel).fillMaxWidth().aspectRatio(1f).clipDrawing().drawWithCache {
            val painter = MotionPainter(colors, typeface)
            // Drawn once and then copied: the page scrolls.
            val still = if (scene != null || size.isEmpty()) null else pictureOf(size.width.toInt(), size.height.toInt(), isSolid = false, this) {
                painter.drawStill(this, book?.layersOf(art, null).orEmpty(), book?.manBounds(art))
            }
            onDrawBehind {
                val now = moment.value
                if (still != null) drawImage(still)
                else if (scene != null && now != null) painter.draw(this, scene, now, MotionTiming.showsWord(scene.motion, now, hasWords))
            }
        })
    }
}

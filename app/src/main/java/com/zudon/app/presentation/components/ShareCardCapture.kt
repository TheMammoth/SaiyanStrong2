package com.zudon.app.presentation.components

import android.content.res.Configuration
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalConfiguration
import com.zudon.app.presentation.theme.AlwaysDay
import com.zudon.app.presentation.theme.LocalManga
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** Makes a picture of the card in a [HiddenShareCard]. */
class ShareCardCapture {
    internal var request by mutableStateOf<CompletableDeferred<ImageBitmap>?>(null)
        private set

    /** null when the card isn't on the screen yet, or a picture is already being made. */
    suspend fun capture(): Bitmap? {
        if (request != null) return null
        val picture = CompletableDeferred<ImageBitmap>()
        request = picture
        return try {
            withTimeoutOrNull(TIMEOUT_MS) { picture.await() }?.asAndroidBitmap()
        } finally {
            request = null
        }
    }

    private companion object {
        const val TIMEOUT_MS = 2_000L
    }
}

/**
 * Lays [content] out at [widthPx] × [heightPx] without showing it (1.dp = 1 px on every phone). It's drawn only when [capture] asks,
 * straight into a bitmap: a graphics layer that is never on the screen gives an empty picture.
 */
@Composable
fun HiddenShareCard(capture: ShareCardCapture, widthPx: Int, heightPx: Int, content: @Composable () -> Unit) {
    // Screen readers skip it too.
    Box(Modifier.size(0.dp).clearAndSetSemantics {}) {
        CompositionLocalProvider(LocalDensity provides Density(1f)) {
            Box(
                // required: the zero-size parent would squeeze it to 0 × 0.
                Modifier.requiredSize(widthPx.dp, heightPx.dp).drawWithContent {
                    val request = capture.request ?: return@drawWithContent
                    val picture = ImageBitmap(widthPx, heightPx)
                    val screenCanvas = drawContext.canvas
                    drawContext.canvas = Canvas(picture)
                    try {
                        drawContent()
                    } finally {
                        drawContext.canvas = screenCanvas
                    }
                    request.complete(picture)
                }
            ) { content() }
        }
    }
}

const val SHARE_CARD_WIDTH_PX = 1080
const val SHARE_CARD_HEIGHT_PX = 1350
private const val CARD_DENSITY = 3f

/**
 * Inside a [HiddenShareCard] of [SHARE_CARD_WIDTH_PX] × [SHARE_CARD_HEIGHT_PX]: a page of 360 × 450 dp in the day edition with
 * normal text, so the app's own parts can be used and the card is the same on every phone. No graphics layers in it.
 */
@Composable
fun ShareCardPage(content: @Composable BoxScope.() -> Unit) {
    val phone = LocalConfiguration.current
    val page = remember(phone) { Configuration(phone).apply { fontScale = 1f; screenWidthDp = (SHARE_CARD_WIDTH_PX / CARD_DENSITY).toInt() } }
    CompositionLocalProvider(LocalDensity provides Density(CARD_DENSITY), LocalConfiguration provides page) {
        AlwaysDay {
            CleanBoxes(false) { Box(Modifier.fillMaxSize().background(LocalManga.current.paper), content = content) }
        }
    }
}

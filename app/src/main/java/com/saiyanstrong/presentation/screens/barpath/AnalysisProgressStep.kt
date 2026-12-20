package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "123 / 450 frames" — or just the count while the total is unknown (container without a frame
 * count). The processed count can pass a container's estimate; the total then follows it. */
internal fun framesLabel(processed: Int, total: Int): String =
    if (total > 0) "$processed / $total frames" else "$processed frames"

/** PROCESSING: tracking the whole video, then the analysis — progress bar (frames processed /
 * total) and Cancel (back to the confirm screen). */
@Composable
fun AnalysisProgressStep(framesProcessed: Int, framesTotal: Int, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "ANALYSING", color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp,
            fontWeight = FontWeight.Black, letterSpacing = 1.sp
        )
        Spacer(Modifier.height(16.dp))
        if (framesTotal > 0) {
            LinearProgressIndicator(
                progress = { (framesProcessed.toFloat() / framesTotal).coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            LinearProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(10.dp))
        Text(
            framesLabel(framesProcessed, framesTotal), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            fontSize = 13.sp, fontFamily = FontFamily.Monospace
        )
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onCancel) {
            Text("CANCEL", fontWeight = FontWeight.Black)
        }
    }
}

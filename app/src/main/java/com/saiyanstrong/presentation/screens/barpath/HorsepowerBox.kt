package com.saiyanstrong.presentation.screens.barpath

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saiyanstrong.domain.util.ConfidenceLevel
import com.saiyanstrong.domain.util.MetricDisplay
import com.saiyanstrong.domain.util.MetricKind
import com.saiyanstrong.domain.util.metricDisplay
import com.saiyanstrong.presentation.components.FitText
import com.saiyanstrong.presentation.components.cutBox
import com.saiyanstrong.presentation.theme.LocalManga
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.util.PowerFormatter

/** Details: the average power of one rep, horsepower big and watts small, or why it isn't shown. [repTitle] says which rep; null = there is only one. */
@Composable
internal fun HorsepowerBox(meanPowerWatts: Double, level: ConfidenceLevel, hasWeight: Boolean, repTitle: String?, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val display = metricDisplay(MetricKind.POWER, level, hasWeight)
    Column(
        modifier.fillMaxWidth().cutBox("horsepower", colors.panel, colors.ink).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (repTitle != null) Text(repTitle, style = SaiyanType.Heading, color = colors.ink)
        when (display) {
            is MetricDisplay.Hidden -> {
                Text("—", style = SaiyanType.Display, color = colors.ink)
                Text(display.reason, style = SaiyanType.Small, color = colors.ink)
            }
            is MetricDisplay.Shown -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitText(PowerFormatter.format(meanPowerWatts), SaiyanType.BigNumber, colors.ink, Modifier.weight(1f, fill = false))
                    if (display.estimated) Text("est.", style = SaiyanType.Body, color = colors.ink)
                }
                Text(PowerFormatter.formatWatts(meanPowerWatts), style = SaiyanType.Body, color = colors.ink)
            }
        }
        Text(
            "Average power on the bar",
            style = SaiyanType.Small, color = colors.muted
        )
    }
}

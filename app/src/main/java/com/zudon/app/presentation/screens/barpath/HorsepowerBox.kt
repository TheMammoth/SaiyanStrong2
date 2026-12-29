package com.zudon.app.presentation.screens.barpath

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
import com.zudon.app.domain.util.ConfidenceLevel
import com.zudon.app.domain.util.MetricDisplay
import com.zudon.app.domain.util.MetricKind
import com.zudon.app.domain.util.metricDisplay
import com.zudon.app.presentation.components.FitText
import com.zudon.app.presentation.components.InkRoom
import com.zudon.app.presentation.components.cutBox
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.PowerFormatter

/** Details: the average power of one rep, horsepower big and watts small, or why it isn't shown. [repTitle] says which rep; null = there is only one. */
@Composable
internal fun HorsepowerBox(meanPowerWatts: Double, level: ConfidenceLevel, hasWeight: Boolean, repTitle: String?, modifier: Modifier = Modifier, isWithBody: Boolean = false) {
    val colors = LocalManga.current
    val display = metricDisplay(MetricKind.POWER, level, hasWeight)
    Column(
        modifier.fillMaxWidth().cutBox("horsepower", colors.panel, colors.ink, inkRoom = InkRoom.InList).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (repTitle != null) Text(repTitle, style = ZudonType.Heading, color = colors.ink)
        when (display) {
            is MetricDisplay.Hidden -> {
                Text("—", style = ZudonType.Display, color = colors.ink)
                Text(display.reason, style = ZudonType.Small, color = colors.ink)
            }
            is MetricDisplay.Shown -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitText(PowerFormatter.format(meanPowerWatts), ZudonType.BigNumber, colors.ink, Modifier.weight(1f, fill = false))
                    if (display.estimated) Text("est.", style = ZudonType.Body, color = colors.ink)
                }
                Text(PowerFormatter.formatWatts(meanPowerWatts), style = ZudonType.Body, color = colors.ink)
            }
        }
        Text(
            if (isWithBody) "Average power, with your body" else "Average power on the bar",
            style = ZudonType.Small, color = colors.muted
        )
    }
}

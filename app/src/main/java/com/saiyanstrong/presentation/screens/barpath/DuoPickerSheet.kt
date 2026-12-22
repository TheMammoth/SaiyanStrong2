package com.saiyanstrong.presentation.screens.barpath

import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.DuoCandidate
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.NeonGreen
import com.saiyanstrong.presentation.theme.PowerAmber
import com.saiyanstrong.util.WeightFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Compare with…": two reps of this set (A rep / B rep chips), or another saved analysis of the same
 * lift (newest first: weight · date · mean velocity). Other analyses need this one saved first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuoPickerSheet(
    repCount: Int,
    defaultRep: Int,
    candidates: List<DuoCandidate>,
    canCompareOthers: Boolean,
    onCompareReps: (repA: Int, repB: Int) -> Unit,
    onCompareAnalysis: (analysisId: Long, repA: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var repA by remember { mutableIntStateOf(defaultRep.coerceIn(0, (repCount - 1).coerceAtLeast(0))) }
    var repB by remember { mutableIntStateOf(if (repCount > 1) (if (repA == repCount - 1) 0 else repCount - 1) else 0) }
    val date = remember { SimpleDateFormat("d MMM yyyy", Locale.US) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MatteBlack) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text("Compare with…", color = NeonGreen, fontWeight = FontWeight.Black, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            Text("Rep from this video (A)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            RepChips(repCount, repA, NeonGreen) { repA = it }
            if (repCount > 1) {
                Spacer(Modifier.height(10.dp))
                Text("Same set — compare with rep (B)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                RepChips(repCount, repB, PowerAmber) { repB = it }
                TextButton(onClick = { onCompareReps(repA, repB) }, enabled = repA != repB) {
                    Text("COMPARE REP ${repA + 1} vs REP ${repB + 1}", color = if (repA != repB) NeonGreen else Color.Gray, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Other sets of this lift", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            when {
                !canCompareOthers -> Text("Save first to compare with other sets.", color = PowerAmber, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                candidates.isEmpty() -> Text("No other saved analyses of this lift yet.", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                else -> LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(candidates, key = { it.id }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onCompareAnalysis(c.id, repA) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c.massKg?.takeIf { it > 0 }?.let { WeightFormatter.format(it) } ?: "—", color = TextHigh, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text(date.format(Date(c.createdAtMs)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.weight(1.3f))
                            Text(c.meanVelocityMs?.let { "${formatSpeed(it)} m/s" } ?: "—", color = PowerAmber, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepChips(count: Int, selected: Int, color: Color, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val on = i == selected
            Text(
                "Rep ${i + 1}", color = if (on) color else TextHigh, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.border(1.dp, if (on) color else Color.Gray, RoundedCornerShape(50)).clickable { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

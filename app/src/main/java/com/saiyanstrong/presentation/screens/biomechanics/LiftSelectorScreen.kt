package com.saiyanstrong.presentation.screens.biomechanics

import com.saiyanstrong.presentation.theme.LocalSaiyanAccent
import com.saiyanstrong.presentation.theme.SaiyanType
import com.saiyanstrong.presentation.components.SaiyanSpacing
import com.saiyanstrong.presentation.theme.TextHigh
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saiyanstrong.domain.model.Archetype
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.presentation.theme.MatteBlack
import com.saiyanstrong.presentation.theme.SaiyanTheme

@Composable
fun LiftSelectorScreen(
    archetype: Archetype,
    onLiftChosen: (LiftType) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(MatteBlack).padding(SaiyanSpacing.Screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("PICK A LIFT", style = SaiyanType.Title, color = TextHigh)
        Text(
            if (archetype == Archetype.ME) "With your own body" else "For the ${archetype.displayName()} build",
            style = SaiyanType.Body,
            color = LocalSaiyanAccent.current,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )
        OutlinedButton(
            onClick = { onLiftChosen(LiftType.SQUAT) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Squat", fontWeight = FontWeight.Black) }

        OutlinedButton(
            onClick = { onLiftChosen(LiftType.DEADLIFT) },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        ) { Text("Deadlift", fontWeight = FontWeight.Black) }

        OutlinedButton(
            onClick = { onLiftChosen(LiftType.OVERHEAD_PRESS) },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        ) { Text("Overhead press", fontWeight = FontWeight.Black) }

        OutlinedButton(
            onClick = { onLiftChosen(LiftType.BENCH) },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        ) { Text("Bench press", fontWeight = FontWeight.Black) }
    }
}

@PreviewLightDark
@Composable
private fun LiftSelectorPreview() {
    SaiyanTheme {
        LiftSelectorScreen(archetype = Archetype.LONG_FEMUR, onLiftChosen = {})
    }
}

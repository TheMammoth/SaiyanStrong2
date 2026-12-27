package com.zudon.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.util.Animal
import com.zudon.app.domain.util.LiftedAnimal
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.HeightFormatter
import com.zudon.app.util.WeightFormatter
import com.zudon.app.util.WorkFormatter

private const val HARD_SPACE = '\u00A0'
private val WidePictureHeight = 280.dp

internal fun LiftedAnimal.workLine() = "Your work: " + WorkFormatter.format(kilojoules, isEstimated).replace(' ', HARD_SPACE)

internal fun LiftedAnimal.title() = "You lifted ${animal.words} ${HeightFormatter.format(heightM)} into the air."

internal fun LiftedAnimal.weightLine() = "For ${animal.words} of ${WeightFormatter.formatTotal(animal.weightKg).replace(' ', HARD_SPACE)}."

/** One sentence. Without the space in "1 200", which would be read as two numbers. */
internal fun LiftedAnimal.spoken(): String {
    val work = WorkFormatter.format(kilojoules, isEstimated).replace("≈ ", "about ")
    val weight = WeightFormatter.format(animal.weightKg)
    return "Your work of $work lifted ${animal.words} of $weight ${HeightFormatter.format(heightM).replace(HARD_SPACE, ' ')} into the air."
}

/** What the work of a workout, a week or a month could have lifted. */
@Composable
fun AnimalCard(lifted: LiftedAnimal, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    val screen = LocalConfiguration.current
    val box = modifier.fillMaxWidth().cutBox("lifted animal", colors.panel, colors.ink, 4.dp, clip = true)
        .clearAndSetSemantics { contentDescription = lifted.spoken() }
    val words = @Composable { place: Modifier ->
        Column(place.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lifted.workLine(), style = ZudonType.Small, color = colors.muted)
            Text(lifted.title(), style = ZudonType.Title, color = colors.ink)
            Text(lifted.weightLine(), style = ZudonType.Small, color = colors.muted)
        }
    }
    if (screen.screenWidthDp > screen.screenHeightDp) Row(box.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        AnimalPicture(lifted.animal, Modifier.weight(1f).heightIn(min = WidePictureHeight).fillMaxHeight())
        Box(Modifier.width(4.dp).fillMaxHeight().background(colors.ink))
        words(Modifier.weight(1f))
    } else Column(box) {
        AnimalPicture(lifted.animal, Modifier.fillMaxWidth().aspectRatio(1f / 1.05f))
        Box(Modifier.fillMaxWidth().height(4.dp).background(colors.ink))
        words(Modifier)
    }
}

@ScreenPreviews
@Composable
private fun AllAnimalsPreview() = ZudonTheme {
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Animal.entries.forEach { AnimalCard(LiftedAnimal(it, heightM = 1.1, kilojoules = it.weightKg * 9.81 * 1.1 / 1000, isEstimated = false)) }
    }
}

@Preview(name = "On its side", widthDp = 740, heightDp = 340)
@Composable
private fun SidewaysAnimalPreview() = ZudonTheme { AnimalCard(LiftedAnimal(Animal.GIRAFFE, heightM = 1.23, kilojoules = 14.5, isEstimated = true)) }

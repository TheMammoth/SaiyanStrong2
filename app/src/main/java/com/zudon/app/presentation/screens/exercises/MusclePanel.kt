package com.zudon.app.presentation.screens.exercises

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.Muscle
import com.zudon.app.domain.model.MuscleMap
import com.zudon.app.domain.model.MuscleSide
import com.zudon.app.presentation.components.MangaPanel
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.components.isBigText
import com.zudon.app.presentation.components.pictureOf
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.MangaColors
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType

/** Between the man from the front and the man from the back, in the units of the file. */
private const val MEN_GAP = 6f

/** What the panel "Muscles" shows. [figures] null = the map is missing or broken: only the names. */
data class ExerciseMuscles(val main: List<Muscle>, val helpers: List<Muscle>, val figures: MuscleFigures?) {
    /** An exercise without mechanics. */
    val isEmpty: Boolean get() = main.isEmpty() && helpers.isEmpty()
}

/** The two men of the muscle map as paths, made once. */
class MuscleFigures private constructor(internal val width: Float, internal val height: Float, internal val sides: List<Side>) {
    internal class Side(val body: Path, val muscles: Map<Muscle, Path>)

    companion object {
        /** Null = a path is broken. */
        fun of(map: MuscleMap): MuscleFigures? = runCatching {
            require(map.width > 0 && map.height > 0)
            MuscleFigures(map.width, map.height, listOf(sideOf(map.front), sideOf(map.back)))
        }.getOrNull()

        private fun sideOf(side: MuscleSide) = Side(pathOf(side.body), side.muscles.mapValues { pathOf(it.value) })

        private fun pathOf(data: String): Path = PathParser().parsePathString(data).toPath()
    }
}

/** The man from both sides with the muscles of the exercise in red, and their names. With big text the names stand under him. */
@Composable
internal fun MusclePanel(muscles: ExerciseMuscles) = MangaPanel("muscles") {
    Text("Muscles", style = ZudonType.Title, color = LocalManga.current.ink)
    val figures = muscles.figures
    when {
        figures == null -> MuscleNames(muscles, Modifier.padding(top = 8.dp))
        isBigText() -> {
            MuscleMen(figures, muscles, Modifier.fillMaxWidth().padding(vertical = 12.dp))
            MuscleNames(muscles)
        }
        else -> Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            MuscleMen(figures, muscles, Modifier.weight(0.54f))
            MuscleNames(muscles, Modifier.weight(0.46f))
        }
    }
}

/** Drawn once and then copied: the page scrolls. Decoration: the names say the same. */
@Composable
private fun MuscleMen(figures: MuscleFigures, muscles: ExerciseMuscles, modifier: Modifier) {
    val colors = LocalManga.current
    val width = figures.width * 2 + MEN_GAP
    Spacer(modifier.aspectRatio(width / figures.height).drawWithCache {
        val picture = if (size.width < 1 || size.height < 1) null else pictureOf(size.width.toInt(), size.height.toInt(), isSolid = false, this) {
            val scale = minOf(size.width / width, size.height / figures.height)
            withTransform({ scale(scale, scale, pivot = Offset.Zero) }) { drawMen(figures, muscles, colors) }
        }
        onDrawBehind { picture?.let { drawImage(it) } }
    })
}

/** No outlines: the lines between the muscles are holes in the body. */
private fun DrawScope.drawMen(figures: MuscleFigures, muscles: ExerciseMuscles, colors: MangaColors) = figures.sides.forEachIndexed { index, side ->
    withTransform({ translate(left = index * (figures.width + MEN_GAP)) }) {
        drawPath(side.body, colors.ink)
        muscles.helpers.mapNotNull(side.muscles::get).forEach { drawPath(it, colors.helper) }
        muscles.main.mapNotNull(side.muscles::get).forEach { drawPath(it, colors.muscle) }
    }
}

@Composable
private fun MuscleNames(muscles: ExerciseMuscles, modifier: Modifier = Modifier) {
    val colors = LocalManga.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (muscles.main.isNotEmpty()) NameGroup("Main", "Main muscles", colors.muscle, muscles.main)
        if (muscles.helpers.isNotEmpty()) NameGroup("Helps", "Helping muscles", colors.helper, muscles.helpers)
    }
}

/** [spoken] = the title for a screen reader, which can't see the colour. */
@Composable
private fun NameGroup(title: String, spoken: String, color: Color, muscles: List<Muscle>) {
    val colors = LocalManga.current
    val names = muscles.joinToString(", ") { it.label }
    Column(Modifier.clearAndSetSemantics { contentDescription = "$spoken: $names" }) {
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(14.dp).background(color))
            Text(title, style = ZudonType.Small, color = colors.muted)
        }
        Text(names, style = ZudonType.Heading, color = colors.ink)
    }
}

@ScreenPreviews
@Composable
private fun MusclePanelPreview() = ZudonTheme {
    LazyColumn(Modifier.background(LocalManga.current.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val box = "M20 10l60 0l0 180l-60 0z"
        val figures = MuscleFigures.of(MuscleMap(100f, 200f, MuscleSide(box, mapOf(Muscle.QUADS to "M30 110l40 0l0 40l-40 0z")), MuscleSide(box, mapOf(Muscle.GLUTES to "M30 90l40 0l0 20l-40 0z"))))
        item { MusclePanel(ExerciseMuscles(listOf(Muscle.QUADS), listOf(Muscle.GLUTES, Muscle.LOWER_BACK), figures)) }
        item { MusclePanel(ExerciseMuscles(listOf(Muscle.SIDE_DELTS), emptyList(), figures = null)) }
    }
}

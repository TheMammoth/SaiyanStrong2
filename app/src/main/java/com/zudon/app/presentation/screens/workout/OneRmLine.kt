package com.zudon.app.presentation.screens.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.usecase.LiftMax
import com.zudon.app.domain.util.OneRm
import com.zudon.app.domain.util.OneRmSets
import com.zudon.app.presentation.components.ScreenPreviews
import com.zudon.app.presentation.theme.LocalManga
import com.zudon.app.presentation.theme.ZudonTheme
import com.zudon.app.presentation.theme.ZudonType
import com.zudon.app.util.WeightFormatter

/** The 1RM of an exercise in the running workout: [best] = before it, [today] = from its ticked sets. */
@Immutable
internal data class OneRmLine(val best: OneRm?, val today: OneRm?) {
    val isBetter: Boolean get() = best != null && today != null && today.kg > best.kg
}

/** null = no number yet, or no [max] because the exercise is a hold or a carry. */
internal fun oneRmLine(max: LiftMax?, sets: List<SetLog>): OneRmLine? {
    if (max == null) return null
    return OneRmLine(max.oneRm, OneRmSets.today(sets)).takeIf { it.best != null || it.today != null }
}

/** "~182 kg"; without "~" it was typed in or really lifted. */
internal fun OneRm.text(): String = (if (isEstimated) "~" else "") + WeightFormatter.format(kg)

/** "1RM ~182 kg, today ~176", and with ▲ when today is better. It only breaks after the comma. */
internal fun OneRmLine.text(): AnnotatedString = buildAnnotatedString {
    fun words(text: String) = append(text.replace(' ', '\u00A0'))
    when {
        best == null -> words("1RM today ${today?.text().orEmpty()}")
        today == null -> words("1RM ${best.text()}")
        else -> {
            words("1RM ${best.text()},")
            append(' ')
            val todayText = "today ${today.text().removeSuffix(" kg")}"
            if (isBetter) withStyle(SpanStyle(fontWeight = FontWeight.Black)) { words("$todayText ▲") } else words(todayText)
        }
    }
}

/** Where the number comes from, for the progress sheet. */
internal fun LiftMax.sourceText(): String? {
    val number = oneRm?.text() ?: return null
    return "1RM $number. " + when {
        max.fixedKg != null -> "The max you typed."
        bestSet == null -> "Estimated from your best set of the last 90 days."
        bestSet.reps == 1 -> "Your best single of the last 90 days."
        else -> "Estimated from your best set of the last 90 days: ${WeightFormatter.format(bestSet.weightKg)} × ${bestSet.reps}."
    }
}

@Composable
internal fun OneRmText(line: OneRmLine, modifier: Modifier = Modifier) =
    Text(remember(line) { line.text() }, modifier, style = ZudonType.Small, color = LocalManga.current.ink)

@ScreenPreviews
@Composable
private fun OneRmPreview() = ZudonTheme {
    val best = OneRm(182.5, isEstimated = true)
    Column(Modifier.background(LocalManga.current.paper).padding(16.dp).width(130.dp)) {
        OneRmText(OneRmLine(best, today = null))
        OneRmText(OneRmLine(best, OneRm(176.0, isEstimated = true)))
        OneRmText(OneRmLine(best, OneRm(185.0, isEstimated = false)))
        OneRmText(OneRmLine(best = null, OneRm(100.0, isEstimated = true)))
    }
}

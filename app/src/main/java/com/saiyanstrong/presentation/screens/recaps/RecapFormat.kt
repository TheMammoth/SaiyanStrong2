package com.saiyanstrong.presentation.screens.recaps

import com.saiyanstrong.domain.model.PowerProgress
import com.saiyanstrong.domain.model.RecapKind
import com.saiyanstrong.domain.model.RecapPeriod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** "Week of 15 Dec 2026" / "December 2026". */
internal fun periodLabel(period: RecapPeriod): String = when (period.kind) {
    RecapKind.WEEK -> "Week of " + SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(period.startMs))
    RecapKind.MONTH -> SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(period.startMs))
}

/** "Ink → Tone: 64% of the way", or the top stage. */
internal fun powerProgressLabel(power: PowerProgress): String {
    val next = power.nextStage ?: return "${power.stage.label} — the top stage"
    return "${power.stage.label} → ${next.label}: %.0f%% of the way".format(Locale.US, power.progress * 100)
}

/** "+5 kg", "−3 kg", "±0 kg", or "first time" without an older best. */
internal fun changeLabel(changeKg: Double?): String {
    val rounded = changeKg?.roundToInt() ?: return "first time"
    return if (rounded == 0) "±0 kg" else "%+d kg".format(Locale.US, rounded).replace('-', '−')
}

internal fun shortDate(ms: Long): String = SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(ms))

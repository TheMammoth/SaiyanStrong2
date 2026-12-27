package com.zudon.app.domain.model

import com.zudon.app.domain.util.LiftArt

/** The manga opening before a recap: what is shown, and when. The same period always gives the same one. */
data class OpeningPlan(
    val kind: RecapKind,
    val times: OpeningTimes,
    /** The pages that fly past: the first one lies there from the start, then one per [OpeningTimes.flips]. */
    val pages: List<OpeningPanel>,
    /** The red page with the best PR, right before the wall. */
    val record: OpeningPanel?,
    /** Exercises there was no time for: only on the wall. */
    val wallOnly: List<OpeningPanel>,
    val totalKg: Double,
    val sets: Int,
    /** "Week 51" or "December". */
    val label: String,
    /** The big word at the hit; null = switched off in Settings → Look. */
    val hitWord: String?,
)

/** One manga panel. [seed]: its lines and its crooked frame, always the same. */
data class OpeningPanel(val seed: Int, val content: PanelContent)

sealed interface PanelContent {
    data class Lift(val art: LiftArt, val side: DrawingSide, val crop: OpeningCrop, val isFirst: Boolean = false) : PanelContent
    data class Words(val text: String) : PanelContent
    data class SoundWord(val text: String) : PanelContent
    data class BestSet(val weightKg: Double, val reps: Int) : PanelContent
    data class Record(val art: LiftArt, val weightKg: Double, val reps: Int) : PanelContent
}

/** What a panel shows of a drawing. An exercise that comes again is shown closer, each time another part of it. */
enum class OpeningCrop { WHOLE, MIDDLE, LEGS, LEFT, RIGHT }

/** Seconds from the start. */
data class OpeningTimes(
    val flips: List<Float>,
    /** null = no PR, so no red page. */
    val record: Float?,
    val wall: Float,
    val morph: Float,
    /** The bar falls on the letters, exactly with the sound. */
    val hit: Float,
    val end: Float,
)

/** The panels next to each other. */
data class OpeningWall(val columns: Int, val rows: Int, val cells: List<Cell>) {
    /** [panel] = its place in the list the wall was made from. [tilt] in radians; [delay] 0..1 = how late it leaves for the letters. */
    data class Cell(val x: Int, val y: Int, val panel: Int, val tilt: Float, val delay: Float)

    val middleX: Int get() = columns / 2
    val middleY: Int get() = rows / 2
}

/** What a period gives to its opening. */
data class OpeningInput(
    val kind: RecapKind,
    /** In the order they were done, each once. */
    val lifts: List<Lift>,
    /** The days (week) or weeks (month) with a workout. */
    val parts: List<Part>,
    val record: PanelContent.Record?,
    val totalKg: Double,
    val sets: Int,
    val label: String,
) {
    data class Lift(val art: LiftArt, val sets: Int)
    data class Part(val name: String, val best: PanelContent.BestSet?)
}

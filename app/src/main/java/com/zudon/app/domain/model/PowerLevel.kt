package com.zudon.app.domain.model

/** Only the labels are shown. The milestones in `assets/recaps/milestones.json` use the names. */
enum class ZudonStage(val label: String, val threshold: Int) {
    SKETCH("Sketch",      0),
    INK("Ink",         20_000),
    TONE("Tone",        50_000),
    IMPACT("Impact",      120_000),
    RED_PRINT("Red print",   300_000),
    FULL_COLOUR("Full colour", 750_000)
}

data class PowerLevel(
    val current: Int,
    val stage: ZudonStage,
    val nextStageThreshold: Int,
    val progressToNext: Float
)

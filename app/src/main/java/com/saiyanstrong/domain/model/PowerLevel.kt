package com.saiyanstrong.domain.model

/** Only the labels are shown. The enum names stay: backups and milestones store them. */
enum class SaiyanStage(val label: String, val threshold: Int) {
    BASE("Sketch",      0),
    SSJ1("Ink",         20_000),
    SSJ2("Tone",        50_000),
    SSJ3("Impact",      120_000),
    SSJ_GOD("Red print",   300_000),
    ULTRA("Full colour", 750_000)
}

data class PowerLevel(
    val current: Int,
    val stage: SaiyanStage,
    val nextStageThreshold: Int,
    val progressToNext: Float
)

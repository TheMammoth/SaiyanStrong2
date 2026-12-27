package com.zudon.app.domain.model

/**
 * The eight levels and the power each one needs: the only place with these numbers. The milestones in
 * `assets/recaps/milestones.json` use the names. Keep them in order, the first one at 0.
 */
enum class ZudonStage(val label: String, val threshold: Int) {
    HUMAN("Human", 0),
    PEAK_HUMAN("Peak human", 40_000),
    ENHANCED_HUMAN("Enhanced human", 150_000),
    SUPERHUMAN("Superhuman", 400_000),
    TITAN("Titan", 1_000_000),
    MYTHIC("Mythic", 2_000_000),
    PLANETARY("Planetary", 3_500_000),
    COSMIC("Cosmic", 6_000_000)
}

data class PowerLevel(
    val current: Int,
    val stage: ZudonStage,
    val nextStageThreshold: Int,
    val progressToNext: Float
)

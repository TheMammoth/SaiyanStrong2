package com.zudon.app.domain.model

/**
 * The eight levels and the power each one and its ranks II and III need: the only place with these numbers. The milestones in
 * `assets/recaps/milestones.json` use the names. Keep them in order, the first one at 0.
 */
enum class ZudonStage(val label: String, val threshold: Int, private val rankTwo: Int? = null, private val rankThree: Int? = null) {
    HUMAN("Human", 0, 13_000, 26_000),
    PEAK_HUMAN("Peak human", 40_000, 75_000, 110_000),
    ENHANCED_HUMAN("Enhanced human", 150_000, 230_000, 310_000),
    SUPERHUMAN("Superhuman", 400_000, 600_000, 800_000),
    TITAN("Titan", 1_000_000, 1_300_000, 1_650_000),
    MYTHIC("Mythic", 2_000_000, 2_500_000, 3_000_000),
    PLANETARY("Planetary", 3_500_000, 4_300_000, 5_100_000),
    COSMIC("Cosmic", 6_000_000);

    /** Rank I, II and III; Cosmic has only itself. */
    val ranks: List<Rank> by lazy { listOfNotNull(threshold, rankTwo, rankThree).mapIndexed { index, limit -> Rank(this, index + 1, limit) } }
}

/** A step inside a level: [number] 1, 2 or 3, from [threshold] power on. Get one from [ZudonStage.ranks]; the higher, the later. */
data class Rank(val stage: ZudonStage, val number: Int, val threshold: Int) : Comparable<Rank> {
    /** "II" */
    val numeral: String get() = "I".repeat(number)

    /** "Titan II", but only "Cosmic". */
    val label: String get() = if (stage.ranks.size == 1) stage.label else "${stage.label} $numeral"

    /** To save and for routes: never change it. */
    val key: String get() = "${stage.name}_$number"

    override fun compareTo(other: Rank): Int = threshold.compareTo(other.threshold)

    companion object {
        /** All of them, the lowest first. */
        val all: List<Rank> by lazy { ZudonStage.entries.flatMap { it.ranks } }

        /** The rank somebody with [power] has. */
        fun of(power: Int): Rank = all.lastOrNull { it.threshold <= power } ?: all.first()

        /** Null at the last level. */
        fun after(power: Int): Rank? = all.firstOrNull { it.threshold > power }

        /** Null when nothing was saved. */
        fun ofKey(key: String?): Rank? = all.firstOrNull { it.key == key }
    }
}

/** [progressToNext] = the way from this rank to the next one, 0 to 1. */
data class PowerLevel(val current: Int, val rank: Rank, val progressToNext: Float) {
    val stage: ZudonStage get() = rank.stage
}

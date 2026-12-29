package com.zudon.app.presentation.components

import com.zudon.app.domain.model.Rank
import com.zudon.app.domain.model.ZudonStage

/** Where the new plate of a rank sits in its picture: [x] and [y] = its middle, all in the units of [LevelView]. The left one is mirrored. */
internal data class RankPlate(val x: Float, val y: Float, val halfWidth: Float, val halfHeight: Float)

/** `PLATE` of docs/ranks/preview.html, for rank II and III. Null for rank I: nothing flies there. */
internal fun plateOf(rank: Rank): RankPlate? = when (rank.stage) {
    ZudonStage.HUMAN -> listOf(RankPlate(72.6f, -200.2f, 2.2f, 7.5f), RankPlate(77f, -200.2f, 2.4f, 7.5f))
    ZudonStage.PEAK_HUMAN -> listOf(RankPlate(75f, -200.2f, 2.2f, 15f), RankPlate(79.4f, -200.3f, 2.4f, 15.1f))
    ZudonStage.ENHANCED_HUMAN -> listOf(RankPlate(81f, -200.2f, 2.2f, 15.7f), RankPlate(85.5f, -200.3f, 2.4f, 16.1f))
    ZudonStage.SUPERHUMAN -> listOf(RankPlate(87.5f, -199.7f, 2.2f, 16.5f), RankPlate(92f, -199.7f, 2.4f, 17.5f))
    ZudonStage.TITAN -> listOf(RankPlate(92.5f, -198.4f, 2.3f, 16.6f), RankPlate(97f, -198.3f, 2.5f, 17.5f))
    ZudonStage.MYTHIC -> listOf(RankPlate(98f, -196.8f, 2.3f, 16.8f), RankPlate(102.3f, -196.5f, 2.5f, 18.2f))
    ZudonStage.PLANETARY -> listOf(RankPlate(103.2f, -194.2f, 2.4f, 17.2f), RankPlate(107.6f, -193.8f, 2.5f, 18.6f))
    ZudonStage.COSMIC -> emptyList()
}.getOrNull(rank.number - 2)

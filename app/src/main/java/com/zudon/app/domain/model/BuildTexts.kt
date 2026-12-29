package com.zudon.app.domain.model

import kotlinx.serialization.Serializable

/**
 * What the page says about a body type in a lift (assets/biomechanics/build_texts.json).
 * No [archetype] = the same for all four: the two presses are written down only once.
 *
 * Design-language policy (spec section 3): [mechanicalFacts]/[stanceCue] must read as
 * mechanical/observational, never prescriptive ("this proportion produces X", not "you should
 * do X").
 */
@Serializable
data class BuildTexts(
    val archetype: Archetype? = null,
    val lift: LiftType,
    val mechanicalFacts: List<String>,
    val stanceCue: String,
    val irrelevantCue: String
) {
    fun isFor(type: Archetype, lift: LiftType): Boolean = this.lift == lift && (archetype == null || archetype == type)
}

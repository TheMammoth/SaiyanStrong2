package com.zudon.app.domain.model

import kotlinx.serialization.Serializable

/**
 * What the page says about a body type in a lift (assets/biomechanics/build_texts.json).
 *
 * Design-language policy (spec section 3): [mechanicalFacts]/[stanceCue] must read as
 * mechanical/observational, never prescriptive ("this proportion produces X", not "you should
 * do X").
 */
@Serializable
data class BuildTexts(
    val archetype: Archetype,
    val lift: LiftType,
    val mechanicalFacts: List<String>,
    val stanceCue: String,
    val irrelevantCue: String
)

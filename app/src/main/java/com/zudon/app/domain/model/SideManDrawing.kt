package com.zudon.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** assets/biomechanics/side_man.json: the man of Body mechanics in parts, in cm, y up, looking right (docs/side_man_v2_spec.md). */
@Serializable
data class SideManDrawing(val parts: Map<String, SideManPart>)

@Serializable
data class SideManPart(
    val bones: List<SideManBone>,
    val paths: List<SideManPath>,
    /** Only a trunk: where neck and shoulder are in the drawing, as x, y. */
    val neck: List<Double>? = null,
    val shoulder: List<Double>? = null
)

/** Where a bone is in the drawing. */
@Serializable
data class SideManBone(val name: String, val from: List<Double>, val to: List<Double>)

@Serializable
data class SideManPath(
    val tone: SideManTone,
    /** x, y, x, y, ... */
    val points: List<Double>,
    /** Per point the bones that move it: index in [SideManPart.bones], share. The shares add up to 1. */
    val weights: List<List<List<Double>>>
)

@Serializable
enum class SideManTone {
    /** The outline, in ink. */
    @SerialName("body") BODY,
    /** A muscle line, in the colour of the panel. */
    @SerialName("line") LINE
}

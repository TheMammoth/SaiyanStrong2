package com.zudon.app.domain.model

import kotlinx.serialization.Serializable

/** assets/muscle_map.json: a man from the front and from the back. Each is [width] × [height], top left = 0, 0. */
@Serializable
data class MuscleMap(val width: Float, val height: Float, val front: MuscleSide, val back: MuscleSide)

@Serializable
data class MuscleSide(
    /** SVG path data, filled. The lines between the muscles are holes in it. */
    val body: String,
    /** Only the muscles that can be seen from this side. */
    val muscles: Map<Muscle, String>
)

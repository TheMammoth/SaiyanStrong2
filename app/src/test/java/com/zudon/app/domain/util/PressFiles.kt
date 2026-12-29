package com.zudon.app.domain.util

import com.zudon.app.domain.model.LiftType
import com.zudon.app.domain.model.PressDrawing
import kotlinx.serialization.json.Json
import java.io.File

/** The real files of the two presses, read once for all tests. */
internal object PressFiles {
    private val json = Json { ignoreUnknownKeys = true }
    val drawings: Map<LiftType, PressDrawing> by lazy {
        mapOf(LiftType.OVERHEAD_PRESS to "man_overhead_press", LiftType.BENCH to "man_bench_press")
            .mapValues { json.decodeFromString<PressDrawing>(File("src/main/assets/biomechanics/${it.value}.json").readText()) }
    }
    val figures: Map<LiftType, PressFigure> by lazy { drawings.mapValues { (lift, drawing) -> PressFigure(lift, drawing) } }
}

package com.saiyanstrong.domain.util

import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.model.DeadliftStance
import com.saiyanstrong.domain.model.ExerciseMechanics
import com.saiyanstrong.domain.model.ExerciseRom
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.MeasuredRom
import com.saiyanstrong.domain.model.MechanicsType
import com.saiyanstrong.domain.model.RomSource
import com.saiyanstrong.domain.model.TapeRom

/**
 * Every exercise's range of motion right now, per style where there is one. Sets without a style use the
 * lift's normal ROM, which only measurements without a style feed. A style uses its own video, then its own
 * tape, then its own squat depth, then the lift's normal ROM (an estimate). Styles with the same settings
 * share their measurements.
 */
class RomBook(
    val mechanics: Map<Int, ExerciseMechanics>,
    private val profile: BodyProfile?,
    tapes: List<MeasuredRom>,
    /** Newest first. */
    videos: List<MeasuredRom>,
    val styles: Map<Int, List<LiftStyle>>
) {
    private val tapesByExercise = tapes.groupBy { it.exerciseId }
    private val videosByExercise = videos.groupBy { it.exerciseId }

    /** Null for holds and carries, and for exercises without mechanics. A [styleId] of null = no style. */
    fun romFor(exerciseId: Int, styleId: Long? = null): ExerciseRom? {
        val m = mechanics[exerciseId]?.takeIf { it.type == MechanicsType.DYNAMIC } ?: return null
        val style = styles[exerciseId]?.firstOrNull { it.id == styleId }
        val ids = if (style == null) setOf<Long?>(null) else LiftStyle.sameSetupIds(styles.getValue(exerciseId), style.id)
        val tape = tapesByExercise[exerciseId].orEmpty().filter { it.styleId in ids }.maxByOrNull { it.atMs }
            ?.let { TapeRom(it.romCm, it.atMs) }
        val videos = videosByExercise[exerciseId].orEmpty().filter { it.styleId in ids }
            .take(WorkCalculator.VIDEO_ROM_SAMPLES).map { it.romCm }
        if (style == null) {
            return ExerciseRom(m, WorkCalculator.resolveRom(m, profile, tape?.romCm, videos), tape, videos.size)
        }
        WorkCalculator.resolveRom(m, null, tape?.romCm, videos)?.let { return ExerciseRom(m, it, tape, videos.size) }
        style.squatHipCm?.let { WorkCalculator.depthRom(m, profile, it) }?.let {
            return ExerciseRom(m, it, tape = null, videoCount = 0, fromStyleDepth = true)
        }
        return ExerciseRom(
            m, romFor(exerciseId)?.result?.copy(estimated = true), tape = null, videoCount = 0, fromNormal = true
        )
    }

    /**
     * What a video from [beforeMs] of this lift should measure ([RomCheck]): only real measurements, never the
     * height-based default, and only earlier videos. The body measurement is for the normal lift, so a sumo
     * deadlift doesn't use it.
     */
    fun usualRomCm(exerciseId: Int, styleId: Long?, beforeMs: Long): Double? {
        val m = mechanics[exerciseId]?.takeIf { it.type == MechanicsType.DYNAMIC } ?: return null
        val style = styles[exerciseId]?.firstOrNull { it.id == styleId }
        val ids = if (style == null) setOf<Long?>(null) else LiftStyle.sameSetupIds(styles.getValue(exerciseId), style.id)
        val tape = tapesByExercise[exerciseId].orEmpty().filter { it.styleId in ids }.maxByOrNull { it.atMs }?.romCm
        val body = style?.squatHipCm?.let { WorkCalculator.depthRom(m, profile, it) }
            ?: WorkCalculator.resolveRom(m, profile, null, emptyList())
                ?.takeIf { it.source == RomSource.BODY && style?.stance != DeadliftStance.SUMO }
        val videos = videosByExercise[exerciseId].orEmpty().filter { it.styleId in ids && it.atMs < beforeMs }.map { it.romCm }
        return RomCheck.usualRomCm(tape, body?.romCm, videos)
    }
}

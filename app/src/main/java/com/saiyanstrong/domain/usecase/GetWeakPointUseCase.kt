package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.Accessory
import com.saiyanstrong.domain.model.DeadliftStance
import com.saiyanstrong.domain.model.DemandJoint
import com.saiyanstrong.domain.model.HeavyAnalysis
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.repository.BarPathRepository
import com.saiyanstrong.domain.repository.SessionRepository
import com.saiyanstrong.domain.repository.UserRepository
import com.saiyanstrong.domain.repository.WeakPointRulesRepository
import com.saiyanstrong.domain.util.StickPoint
import com.saiyanstrong.domain.util.StickingPattern
import com.saiyanstrong.domain.util.WeakPointFinder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Which joint works hardest where the bar slows, or why that isn't known. */
sealed interface JointAnswer {
    data class Known(val joint: DemandJoint) : JointAnswer
    data object TooClose : JointAnswer
    data object NeedsKneeTravel : JointAnswer
    /** The measured knee travel can't be drawn with the other measurements. */
    data object KneeTravelDoesNotFit : JointAnswer
    data object NeedsBodyweight : JointAnswer
    data object NeedsBody : JointAnswer
    /** Bench and sumo. */
    data object NeedsFrontView : JointAnswer
}

data class WeakPoint(
    val pattern: StickingPattern,
    /** From this weight a set counts as heavy; null = no set logged to work it out from. */
    val heavyFromKg: Double?,
    /** Only when a point was found. */
    val joint: JointAnswer? = null,
    val accessories: List<Accessory> = emptyList()
)

/** Where the user's heavy sets of a squat, deadlift or bench slow down. Calculated on the phone, nothing is stored. */
class GetWeakPointUseCase @Inject constructor(
    private val barPathRepository: BarPathRepository,
    private val sessionRepository: SessionRepository,
    private val userRepository: UserRepository,
    private val rulesRepository: WeakPointRulesRepository,
    private val getMyStickmanUseCase: GetMyStickmanUseCase,
    private val analyzeVideoSetUseCase: AnalyzeVideoSetUseCase,
    private val estimateOneRepMaxUseCase: EstimateOneRepMaxUseCase
) {
    /** [styleIds] = the styles whose sets count (null in the set = no style). */
    suspend fun execute(
        lift: LiftType, styleId: Long?, styleIds: Set<Long?>, nowMs: Long = System.currentTimeMillis()
    ): WeakPoint = withContext(Dispatchers.Default) {
        val sinceMs = nowMs - WINDOW_MS
        // The formula says little about long sets.
        val oneRepMax = sessionRepository.getExerciseHistory(lift.exerciseId).first()
            .filter { it.dateMs >= sinceMs && it.weightKg > 0 && it.reps in 1..MAX_REPS && it.styleId in styleIds }
            .maxOfOrNull { estimateOneRepMaxUseCase.execute(it.weightKg, it.reps) }
            ?: return@withContext WeakPoint(StickingPattern.NeedsSets(WeakPointFinder.MIN_SETS), null)
        val heavyFromKg = WeakPointFinder.HEAVY_SHARE * oneRepMax
        val sets = barPathRepository.getHeavyAnalyses(lift.exerciseId, sinceMs, heavyFromKg, styleIds, WeakPointFinder.MAX_SETS)
        val pattern = WeakPointFinder.find(sets.map { stickPoint(it) })
        if (pattern !is StickingPattern.Found) return@withContext WeakPoint(pattern, heavyFromKg)

        val joint = joint(lift, styleId, pattern)
        val accessories = rulesRepository.getRules()
            ?.accessoriesFor(lift.exerciseId, pattern.fraction, (joint as? JointAnswer.Known)?.joint).orEmpty()
        WeakPoint(pattern, heavyFromKg, joint, accessories)
    }

    /**
     * The slowest rep with a clear sticking point, worked out again from the saved bar track: the database only
     * keeps the fastest rep, which slows the least. That one is used when there is no track.
     */
    private suspend fun stickPoint(set: HeavyAnalysis): StickPoint? {
        val scale = set.metersPerPixel
        val track = set.trackPath?.let { barPathRepository.loadTrack(it) }.orEmpty()
        if (scale != null && track.size >= 2) {
            val reps = runCatching {
                analyzeVideoSetUseCase.execute(analyzeVideoSetUseCase.cleanTrack(track, scale), scale, set.massKg)
                    .mapNotNull { it.analysis.metrics }
            }.getOrDefault(emptyList())
            if (reps.isNotEmpty()) {
                val rep = reps.filter { it.stickingPoint != null && it.romCm > 0 }.minByOrNull { it.meanConcentricVelocityMs }
                return rep?.let { StickPoint(it.stickingPoint!!.heightCm, it.romCm, set.massKg) }
            }
        }
        return set.storedStickingCm?.let { StickPoint(it, set.storedRomCm, set.massKg) }
    }

    private suspend fun joint(lift: LiftType, styleId: Long?, found: StickingPattern.Found): JointAnswer {
        if (lift != LiftType.SQUAT && lift != LiftType.DEADLIFT) return JointAnswer.NeedsFrontView
        val me = getMyStickmanUseCase.execute(lift, styleId).first() ?: return JointAnswer.NeedsBody
        if (me.style?.stance == DeadliftStance.SUMO) return JointAnswer.NeedsFrontView
        if (me.adjustedKneeTravelCm != null) return JointAnswer.KneeTravelDoesNotFit
        val bodyweightKg = userRepository.getBodyWeightLogs().first().maxByOrNull { it.dateMs }?.weightKg
            ?: return JointAnswer.NeedsBodyweight
        val demands = (listOf(me.motion) + me.alternatives)
            .mapNotNull { WeakPointFinder.demandAt(it, lift, found.fraction, found.massKg, bodyweightKg) }
        val joint = WeakPointFinder.hardestJoint(demands)
        return when {
            joint != null -> JointAnswer.Known(joint)
            me.alternatives.isNotEmpty() -> JointAnswer.NeedsKneeTravel
            else -> JointAnswer.TooClose
        }
    }

    private companion object {
        const val WINDOW_MS = 90L * 24 * 60 * 60 * 1000
        const val MAX_REPS = 10
    }
}

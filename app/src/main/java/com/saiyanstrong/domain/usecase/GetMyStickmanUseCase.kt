package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.BodyProfile
import com.saiyanstrong.domain.model.ExerciseRom
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.model.RomSource
import com.saiyanstrong.domain.repository.BodyProfileRepository
import com.saiyanstrong.domain.util.BodyLengths
import com.saiyanstrong.domain.util.BodyMotion
import com.saiyanstrong.domain.util.BodyStickmanBuilder
import com.saiyanstrong.domain.util.RomBook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import kotlin.math.abs

val LiftType.exerciseId: Int
    get() = when (this) {
        LiftType.SQUAT -> 1
        LiftType.DEADLIFT -> 2
        LiftType.BENCH -> 3
        LiftType.OVERHEAD_PRESS -> 4
    }

/** The user's own body doing a [LiftType], with what it was drawn from. */
data class MyStickman(
    val body: BodyLengths,
    val motion: BodyMotion,
    /** The range of motion the app uses for this lift and style. */
    val rom: ExerciseRom?,
    /** The lift's styles to choose from (not the removed ones). */
    val styles: List<LiftStyle>,
    val style: LiftStyle?,
    /** The knee travel was measured for exactly this style (or for the normal squat when there is none). */
    val hasOwnKneeTravel: Boolean,
    /** Squat without a knee travel: the same rep with the shins as upright and as far forward as they may really be. */
    val alternatives: List<BodyMotion>
) {
    /**
     * The knee travel in the squat drawing when it had to differ from the measured one, because the bar couldn't
     * stay over mid-foot with these lengths; null when it fits.
     */
    val adjustedKneeTravelCm: Double?
        get() {
            val measured = body.kneeTravelCm ?: return null
            val drawn = motion.sideAt?.invoke(0.5f)?.kneeX ?: return null
            return drawn.takeIf { abs(it - measured) > 1.0 }
        }
}

/** Live: a new measurement redraws it. Null without a body profile. */
class GetMyStickmanUseCase @Inject constructor(
    private val bodyProfileRepository: BodyProfileRepository,
    private val getRomBookUseCase: GetRomBookUseCase
) {
    fun execute(lift: LiftType, styleId: Long? = null): Flow<MyStickman?> =
        combine(bodyProfileRepository.getLatest(), getRomBookUseCase.execute()) { profile, book ->
            profile?.let { stickman(it, book, lift, styleId) }
        }

    private fun stickman(profile: BodyProfile, book: RomBook, lift: LiftType, styleId: Long?): MyStickman {
        val styles = book.styles[lift.exerciseId].orEmpty().filter { !it.archived }
        val style = styles.firstOrNull { it.id == styleId }
        val body = BodyLengths.from(profile).withSquatOf(style)
        val rom = book.romFor(lift.exerciseId, style?.id)
        fun build(shinDeg: Double? = null) =
            BodyStickmanBuilder.build(body, lift, rom?.result?.romCm, style?.barPosition, shinDeg)

        val motion = build()
        val shin = motion.shinLeanDeg
        val alternatives = if (lift == LiftType.SQUAT && body.kneeTravelCm == null && shin != null) {
            // One centimetre of bar distance moves the shin by up to 5 degrees, so a guessed distance says even less.
            val measured = rom != null && !rom.fromNormal && rom.result?.source in listOf(RomSource.VIDEO, RomSource.TAPE)
            val slack = if (measured) 5.0 else 10.0
            listOf(shin - slack, shin + slack).map { build(it.coerceIn(BodyStickmanBuilder.SHIN_RANGE_DEG)) }
        } else emptyList()
        val own = if (style == null) body.kneeTravelCm != null else style.kneeTravelCm != null
        return MyStickman(body, motion, rom, styles, style, own, alternatives)
    }
}

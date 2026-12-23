package com.saiyanstrong.domain.usecase

import com.saiyanstrong.domain.model.ExerciseRom
import com.saiyanstrong.domain.model.LiftStyle
import com.saiyanstrong.domain.model.LiftType
import com.saiyanstrong.domain.repository.BodyProfileRepository
import com.saiyanstrong.domain.util.BodyLengths
import com.saiyanstrong.domain.util.BodyMotion
import com.saiyanstrong.domain.util.BodyStickmanBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** The user's own body doing [LiftType], with what it was drawn from. */
data class MyStickman(
    val body: BodyLengths,
    val motion: BodyMotion,
    /** The range of motion the app uses for this lift and style. */
    val rom: ExerciseRom?,
    /** The lift's styles to choose from (not the removed ones). */
    val styles: List<LiftStyle>,
    val style: LiftStyle?
)

/** Live: a new measurement redraws it. Null without a body profile. */
class GetMyStickmanUseCase @Inject constructor(
    private val bodyProfileRepository: BodyProfileRepository,
    private val getRomBookUseCase: GetRomBookUseCase
) {
    fun execute(lift: LiftType, styleId: Long? = null): Flow<MyStickman?> =
        combine(bodyProfileRepository.getLatest(), getRomBookUseCase.execute()) { profile, book ->
            profile ?: return@combine null
            val exerciseId = when (lift) {
                LiftType.SQUAT -> 1
                LiftType.DEADLIFT -> 2
                LiftType.BENCH -> 3
                LiftType.OVERHEAD_PRESS -> 4
            }
            val styles = book.styles[exerciseId].orEmpty().filter { !it.archived }
            val style = styles.firstOrNull { it.id == styleId }
            val measured = BodyLengths.from(profile)
            val body = measured.copy(squatHipCm = style?.squatHipCm?.takeIf { it < measured.hipCm } ?: measured.squatHipCm)
            val rom = book.romFor(exerciseId, style?.id)
            MyStickman(body, BodyStickmanBuilder.build(body, lift, rom?.result?.romCm, style?.barPosition), rom, styles, style)
        }
}

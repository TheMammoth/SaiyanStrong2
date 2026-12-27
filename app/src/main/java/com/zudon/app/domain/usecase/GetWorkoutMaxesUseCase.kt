package com.zudon.app.domain.usecase

import com.zudon.app.domain.model.ExerciseSetHistory
import com.zudon.app.domain.model.MechanicsType
import com.zudon.app.domain.repository.MechanicsRepository
import com.zudon.app.domain.repository.SessionRepository
import com.zudon.app.domain.util.OneRm
import com.zudon.app.domain.util.OneRmSets
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn

/** The [max] of an exercise before this workout, and the set its automatic number comes from. */
data class LiftMax(val max: ExerciseMax, val bestSet: ExerciseSetHistory? = null) {
    /** null = no number yet. */
    val oneRm: OneRm? get() = max.kg?.let { OneRm(it, isEstimated = max.fixedKg == null && bestSet?.reps != 1) }
}

/** The max of every exercise of a workout. Holds and carries have no entry: there is no 1RM for them. */
class GetWorkoutMaxesUseCase @Inject constructor(
    private val getExerciseMaxUseCase: GetExerciseMaxUseCase,
    private val sessionRepository: SessionRepository,
    private val mechanicsRepository: MechanicsRepository
) {
    fun execute(exerciseIds: Set<Int>): Flow<Map<Int, LiftMax>> = flow {
        val mechanics = mechanicsRepository.getAll()
        val lifts = exerciseIds.filter { mechanics[it]?.type == MechanicsType.DYNAMIC }
        emitAll(if (lifts.isEmpty()) flowOf(emptyMap()) else combine(lifts.map(::maxOf)) { it.toMap() })
    }.flowOn(Dispatchers.Default)

    private fun maxOf(exerciseId: Int): Flow<Pair<Int, LiftMax>> = combine(
        getExerciseMaxUseCase.execute(exerciseId), sessionRepository.getExerciseHistory(exerciseId)
    ) { max, history -> exerciseId to LiftMax(max, max.autoKg?.let { OneRmSets.behind(it, history) }) }
}

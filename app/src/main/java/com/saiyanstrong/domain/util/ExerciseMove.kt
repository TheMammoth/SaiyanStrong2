package com.saiyanstrong.domain.util

/** An exercise of a finished workout with its sets in order. [id] 0 = not in the workout yet. */
data class LoggedExercise(val id: Long, val exerciseId: Int, val supersetGroup: Int?, val setIds: List<Long>)

/** Sets that were logged for the wrong exercise. Pure. */
object ExerciseMove {
    private val supersets = Supersets<LoggedExercise>({ it.supersetGroup }, { exercise, group -> exercise.copy(supersetGroup = group) })

    /**
     * The workout with [setIds] moved to [exerciseId]: at the end of that exercise when the workout has it. If not, it takes
     * the place of an exercise that has no sets left, or comes right after the old one (after its whole superset).
     */
    fun move(workout: List<LoggedExercise>, setIds: Set<Long>, exerciseId: Int): List<LoggedExercise> {
        val moved = workout.filter { it.exerciseId != exerciseId }.flatMap { it.setIds }.filter { it in setIds }
        if (moved.isEmpty()) return workout
        val from = workout.indexOfFirst { it.exerciseId != exerciseId && it.setIds.any(moved::contains) }
        val left = workout.map { if (it.exerciseId == exerciseId) it else it.copy(setIds = it.setIds - moved.toSet()) }
        val target = left.indexOfLast { it.exerciseId == exerciseId }
        val result = left.toMutableList()
        when {
            target >= 0 -> result[target] = left[target].copy(setIds = left[target].setIds + moved)
            left[from].setIds.isEmpty() -> result[from] = LoggedExercise(0, exerciseId, left[from].supersetGroup, moved)
            else -> {
                var end = 0
                val blockEnd = supersets.blocks(left).map { block -> end += block.size; end }.first { it > from }
                result.add(blockEnd, LoggedExercise(0, exerciseId, supersetGroup = null, setIds = moved))
            }
        }
        val emptied = workout.filter { it.setIds.isNotEmpty() }.map { it.id }.toSet()
        return supersets.clean(result.filterNot { it.setIds.isEmpty() && it.id in emptied })
    }
}

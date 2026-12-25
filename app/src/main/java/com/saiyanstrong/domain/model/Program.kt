package com.saiyanstrong.domain.model

/** A place in a program, both 1-based. */
data class ProgramPosition(val week: Int, val day: Int) {
    val label: String get() = "Week $week · Day $day"
}

/** One day of a program; [template] belongs to this day only and carries its name. */
data class ProgramDay(val id: Long, val position: ProgramPosition, val template: WorkoutTemplate)

data class Program(
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val weeks: Int,
    val daysPerWeek: Int,
    val days: List<ProgramDay> = emptyList()
) {
    fun dayAt(position: ProgramPosition): ProgramDay? = days.firstOrNull { it.position == position }

    fun daysOfWeek(week: Int): List<ProgramDay> = days.filter { it.position.week == week }

    companion object {
        const val MAX_WEEKS = 52
        const val MAX_DAYS_PER_WEEK = 7
    }
}

/** The one program being done now. */
data class ActiveProgram(
    val runId: Long,
    val startedMs: Long,
    val program: Program,
    val position: ProgramPosition,
    /** Exercise id → kg earned in this run, on top of the plan. */
    val addedKg: Map<Int, Double> = emptyMap()
) {
    val today: ProgramDay? get() = program.dayAt(position)
}

/** A program done to the end. */
data class FinishedRun(val id: Long, val program: Program, val startedMs: Long, val finishedMs: Long)

/** Best estimated 1RM of a lift before and during a program. */
data class LiftChange(val name: String, val exerciseId: Int, val beforeKg: Double, val duringKg: Double)

data class ProgramResult(val run: FinishedRun, val daysDone: Int, val lifts: List<LiftChange>)

/** What "copy week" changes on the way. All zero = a plain copy. */
data class WeekChange(
    /** Points added to % of max targets: 80% + 2.5 = 82.5%. */
    val percentPoints: Double = 0.0,
    val kg: Double = 0.0,
    val rpe: Float = 0f,
    /** Work or back-off sets added (or removed) per exercise. */
    val sets: Int = 0
)

package com.zudon.app.domain.util

import com.zudon.app.domain.model.BodyWeightLog
import com.zudon.app.domain.model.ExerciseLog
import com.zudon.app.domain.model.LiftStyle
import com.zudon.app.domain.model.Program
import com.zudon.app.domain.model.SavedVideoRep
import com.zudon.app.domain.model.SetLog
import com.zudon.app.domain.model.WorkoutSession
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The export's CSV files: metric units, decimal dots, a header row, dates that sort. Pure. */
class TrainingCsv(private val zone: ZoneId) {

    /** Oldest first. [stylesById] = style id → style. */
    fun sets(sessions: List<WorkoutSession>, stylesById: Map<Long, LiftStyle>, workContext: WorkContext): String = csv(
        "date", "session", "exercise", "set", "set_type", "style", "kg", "reps", "rpe", "failure", "work_kj", "work_estimated"
    ) {
        sessions.sortedBy { it.dateMs }.forEach { session ->
            session.exerciseLogs.sortedBy { it.orderIndex }.forEach { log ->
                numbered(log).forEach { (set, number) ->
                    val work = workContext.workFor(log.exercise.id, set)
                    row(
                        date(session.dateMs), text(session.title), text(log.exercise.name), "$number", set.setType.label,
                        text(set.styleId?.let { stylesById[it]?.name }.orEmpty()), number(set.weightKg), "${set.reps}",
                        number(set.rpe?.toDouble()), yesNo(set.isFailure), number(work.kilojoules, 3),
                        if (work.kilojoules == null) "" else yesNo(work.estimated)
                    )
                }
            }
        }
    }

    fun bodyweight(logs: List<BodyWeightLog>): String = csv("date", "kg") {
        logs.sortedBy { it.dateMs }.forEach { row(date(it.dateMs), number(it.weightKg)) }
    }

    /** Speed and ROM stay empty for RED videos, as in the app. The set number is empty for a video without a set. */
    fun videoReps(reps: List<SavedVideoRep>, sessions: List<WorkoutSession>): String = csv(
        "date", "exercise", "set", "rep", "mean_m_s", "peak_m_s", "rom_cm", "confidence"
    ) {
        val setNumbers = sessions.flatMap { it.exerciseLogs }.flatMap(::numbered).associate { (set, number) -> set.id to number }
        reps.sortedBy { it.createdAtMs }.forEach { rep ->
            val isHidden = rep.confidence == ConfidenceLevel.RED.name
            row(
                date(rep.createdAtMs), text(rep.exerciseName), rep.setLogId?.let { setNumbers[it] }?.toString().orEmpty(),
                if (rep.analysisId != null) "fastest" else "",
                number(rep.meanVelocityMs.takeUnless { isHidden }, 3), number(rep.peakVelocityMs.takeUnless { isHidden }, 3),
                number(rep.romCm.takeUnless { isHidden }, 1), rep.confidence?.lowercase().orEmpty()
            )
        }
    }

    /** One row per planned day; the date is the last time it was done. */
    fun programs(programs: List<Program>, sessions: List<WorkoutSession>): String = csv("program", "week", "day", "day_name", "date_done") {
        val lastDoneMs = sessions.filter { it.programDayId != null }.groupBy { it.programDayId }.mapValues { (_, done) -> done.maxOf { it.dateMs } }
        programs.forEach { program ->
            program.days.sortedWith(compareBy({ it.position.week }, { it.position.day })).forEach { day ->
                row(
                    text(program.name), "${day.position.week}", "${day.position.day}", text(day.template.name),
                    lastDoneMs[day.id]?.let(::date).orEmpty()
                )
            }
        }
    }

    /** The sets in their order, with the number the app shows: warm-ups have their own count. */
    private fun numbered(log: ExerciseLog): List<Pair<SetLog, Int>> {
        val sets = log.sets.sortedBy { it.setNumber }
        return sets.zip(setNumbers(sets.map { it.setType }).map { it.number })
    }

    private class Rows(private val out: StringBuilder) {
        fun row(vararg cells: String) {
            cells.joinTo(out, ",") { cell -> if (cell.any { it in QUOTED }) "\"" + cell.replace("\"", "\"\"") + "\"" else cell }
            out.append("\r\n")
        }
    }

    private fun csv(vararg header: String, write: Rows.() -> Unit): String =
        buildString { Rows(this).apply { row(*header) }.write() }

    private fun date(timeMs: Long): String = DATE.format(Instant.ofEpochMilli(timeMs).atZone(zone))

    private fun yesNo(value: Boolean): String = if (value) "yes" else "no"

    /** Up to [decimals] decimals, always with a dot. */
    private fun number(value: Double?, decimals: Int = 2): String {
        if (value == null || !value.isFinite()) return ""
        val rounded = BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP)
        return if (rounded.signum() == 0) "0" else rounded.stripTrailingZeros().toPlainString()
    }

    /** Text the user can type: a spreadsheet must not run it as a formula. */
    private fun text(value: String): String = if (value.trimStart().firstOrNull() in FORMULA_STARTS) "'$value" else value

    private companion object {
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", java.util.Locale.ROOT)
        val QUOTED = setOf(',', '"', '\n', '\r')
        val FORMULA_STARTS = setOf('=', '+', '-', '@')
    }
}

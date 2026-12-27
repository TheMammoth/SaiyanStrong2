package com.zudon.app.domain.util

import com.zudon.app.domain.model.OpeningInput
import com.zudon.app.domain.model.PanelContent
import com.zudon.app.domain.model.RecapKind

/** The example numbers of docs/opening/preview.html, for "Show me an example" in Settings. Not from the user's workouts. */
object OpeningExample {
    /** Ids of `ExerciseSeedData`: squat, leg press, calf raise, bench press, … */
    private val weekLifts = listOf(1, 9, 17, 3, 45, 59, 2, 78, 4, 52)
    private val monthLifts = listOf(1, 2, 3, 4, 5, 25, 45, 30, 9, 29, 52, 50, 10, 7, 14, 15, 17, 46, 44, 42, 116, 26, 8, 111)

    fun of(kind: RecapKind): OpeningInput = when (kind) {
        RecapKind.WEEK -> OpeningInput(
            kind, lifts(weekLifts),
            parts = listOf(part("Monday", 182.5, 3), part("Wednesday", 120.0, 5), OpeningInput.Part("Friday", null)),
            record = record, totalKg = 24_500.0, sets = 60, label = "Week 51"
        )
        RecapKind.MONTH -> OpeningInput(
            kind, lifts(monthLifts),
            parts = listOf(part("Week 1", 182.5, 3), part("Week 2", 120.0, 5), part("Week 3", 80.0, 6), part("Week 4", 100.0, 8)),
            record = record, totalKg = 112_400.0, sets = 260, label = "December"
        )
    }

    private val record get() = PanelContent.Record(LiftArt(2, HeroPose.DEADLIFT), 200.0, 3)
    private fun lifts(ids: List<Int>) = ids.map { OpeningInput.Lift(LiftArt(it, HeroPose.PLATE), sets = 4) }
    private fun part(name: String, weightKg: Double, reps: Int) = OpeningInput.Part(name, PanelContent.BestSet(weightKg, reps))
}

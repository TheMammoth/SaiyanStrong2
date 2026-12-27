package com.zudon.app.domain.util

import com.zudon.app.domain.model.DrawingSide
import com.zudon.app.domain.model.OpeningCrop
import com.zudon.app.domain.model.OpeningInput
import com.zudon.app.domain.model.OpeningPanel
import com.zudon.app.domain.model.OpeningPlan
import com.zudon.app.domain.model.OpeningWall
import com.zudon.app.domain.model.PanelContent
import com.zudon.app.domain.model.RecapKind

/** Puts the pages of an opening in order, as in docs/opening/preview.html. Nothing is by chance. Pure. */
object OpeningPlanner {
    private const val MAX_LIFTS = 24
    private const val FIRST_SEED = 100
    private const val WALL_ONLY_SEED = 200
    private const val RECORD_SEED = 777

    /** [soundWords] = the switch in Settings → Look. */
    fun plan(input: OpeningInput, soundWords: Boolean): OpeningPlan {
        val times = OpeningTiming.of(input.kind, input.record != null)
        val texts = texts(input, soundWords)
        val pageCount = times.flips.size + 1
        // Every fourth page has words on it, as long as there are some.
        val textPages = (0 until pageCount).filter { it > 1 && it % 4 == 3 }.take(texts.size)
        val turns = (pageCount - textPages.size + 1) / 2
        val lifts = input.lifts.withMostSets(MAX_LIFTS)
        val flying = lifts.withMostSets(turns)
        val shows = shows(flying, turns)
        var liftPage = 0
        val pages = List(pageCount) { index ->
            val textIndex = textPages.indexOf(index)
            val content = if (textIndex >= 0) texts[textIndex] else {
                val (lift, timesBefore) = shows[liftPage / 2]
                val side = if (liftPage % 2 == 0) DrawingSide.START else DrawingSide.FINISH
                liftPage++
                PanelContent.Lift(lift.art, side, OpeningCrop.entries[timesBefore % OpeningCrop.entries.size], isFirst = index == 0)
            }
            OpeningPanel(FIRST_SEED + index, content)
        }
        return OpeningPlan(
            kind = input.kind, times = times, pages = pages,
            record = input.record?.let { OpeningPanel(RECORD_SEED, it) },
            wallOnly = (lifts - flying.toSet()).mapIndexed { index, lift ->
                OpeningPanel(WALL_ONLY_SEED + index, PanelContent.Lift(lift.art, DrawingSide.FINISH, OpeningCrop.WHOLE))
            },
            totalKg = input.totalKg, sets = input.sets, label = input.label,
            hitWord = if (soundWords) "ズドン" else null
        )
    }

    /** All pictures of an opening; [OpeningWall.Cell.panel] counts in this list. */
    fun panelsOf(plan: OpeningPlan): List<OpeningPanel> = plan.pages + plan.wallOnly + listOfNotNull(plan.record)

    /** [isWide] = the phone on its side. The page that was seen last is in the middle, and every exercise is there. */
    fun wallOf(plan: OpeningPlan, isWide: Boolean): OpeningWall {
        val (short, long) = when (plan.kind) {
            RecapKind.WEEK -> 5 to 7
            RecapKind.MONTH -> 8 to 11
        }
        val columns = if (isWide) long else short
        val rows = if (isWide) short else long
        val panels = panelsOf(plan)
        val pool = panels.indices.filter { panels[it].content is PanelContent.Lift }
        val middle = if (plan.record != null) panels.lastIndex else plan.pages.lastIndex
        val random = SeededRandom(if (plan.kind == RecapKind.WEEK) 3 else 9)
        val cells = ArrayList<OpeningWall.Cell>()
        for (y in 0 until rows) for (x in 0 until columns) {
            val isMiddle = x == columns / 2 && y == rows / 2
            val panel = if (isMiddle) middle else pool[(x * 3 + y * 5 + (random.next() * 3).toInt()) % pool.size]
            cells += OpeningWall.Cell(x, y, panel, tilt = (random.next() - 0.5f) * 0.05f, delay = random.next())
        }
        val counts = cells.groupingBy { it.panel }.eachCount().toMutableMap()
        for (missing in pool.filter { it !in counts }) {
            val place = cells.indices.filter { cells[it].panel != middle && counts.getValue(cells[it].panel) > 1 }.maxByOrNull { counts.getValue(cells[it].panel) } ?: break
            counts[cells[place].panel] = counts.getValue(cells[place].panel) - 1
            counts[missing] = 1
            cells[place] = cells[place].copy(panel = missing)
        }
        return OpeningWall(columns, rows, cells)
    }

    /** "Monday", its best set, "Wednesday", … A month has two sound words between them. */
    private fun texts(input: OpeningInput, soundWords: Boolean): List<PanelContent> = input.parts.flatMapIndexed { index, part ->
        val word = when {
            input.kind == RecapKind.WEEK || !soundWords -> null
            index == 0 -> "ガン!"
            index == 2 -> "ドン!"
            else -> null
        }
        listOfNotNull(PanelContent.Words(part.name), part.best, word?.let(PanelContent::SoundWord))
    }

    /** The [count] with the most sets, still in the order they were done. */
    private fun List<OpeningInput.Lift>.withMostSets(count: Int): List<OpeningInput.Lift> {
        if (size <= count) return this
        val kept = indices.sortedByDescending { this[it].sets }.take(count).toSet()
        return filterIndexed { index, _ -> index in kept }
    }

    /**
     * Which exercise has its turn, and how often it was there before. First every one once, in order; then the ones with more sets come
     * more often, never twice in a row (unless there's only one).
     */
    private fun shows(lifts: List<OpeningInput.Lift>, turns: Int): List<Pair<OpeningInput.Lift, Int>> {
        val shown = IntArray(lifts.size)
        var last = -1
        return List(turns) { turn ->
            val next = if (turn < lifts.size) turn else {
                lifts.indices.filter { it != last || lifts.size == 1 }.maxBy { lifts[it].sets.toDouble() / shown[it] }
            }
            last = next
            lifts[next] to shown[next]++
        }
    }
}

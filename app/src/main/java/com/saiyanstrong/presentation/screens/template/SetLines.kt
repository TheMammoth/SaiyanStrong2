package com.saiyanstrong.presentation.screens.template

import com.saiyanstrong.domain.model.TemplateSet
import com.saiyanstrong.presentation.screens.workout.summary

/** Equal sets that follow each other in one line: "1 set: 3 @ RPE 8", "3 sets: 5 × 80%". */
internal fun List<TemplateSet>.setLines(): List<String> {
    val groups = mutableListOf<Pair<TemplateSet, Int>>()
    forEach { set ->
        val last = groups.lastOrNull()
        if (last?.first == set) groups[groups.lastIndex] = set to last.second + 1 else groups += set to 1
    }
    return groups.map { (set, count) -> (if (count == 1) "1 set: " else "$count sets: ") + set.summary() }
}

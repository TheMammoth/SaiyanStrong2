package com.zudon.app.domain.util

import com.zudon.app.domain.model.SetType

// The number the user sees for a set. Not SetLog.setNumber: that one is the place in the list, for the order and for every link to a set. Pure.

/** [number] of [total] sets of the same kind: warm-ups have their own count, all other types count together. */
data class SetNumber(val number: Int, val total: Int, val isWarmup: Boolean) {
    /** "Set 2" or "Warm-up 1". */
    val name: String get() = if (isWarmup) "Warm-up $number" else "Set $number"
    /** Inside a sentence: "set 2" or "warm-up 1". */
    val inText: String get() = name.replaceFirstChar { it.lowercase() }
    /** "set 2 of 5" */
    val ofTotal: String get() = "$inText of $total"
}

/** The numbers of all sets of one exercise, ticked and not ticked, from their [types] in the order of the list. */
fun setNumbers(types: List<SetType>): List<SetNumber> {
    val warmups = types.count { it == SetType.WARMUP }
    var warmup = 0
    var other = 0
    return types.map {
        if (it == SetType.WARMUP) SetNumber(++warmup, warmups, isWarmup = true) else SetNumber(++other, types.size - warmups, isWarmup = false)
    }
}

/** One set among the sets of its exercise; [index] = its place in the list, from 0. */
data class SetPlace(val types: List<SetType>, val index: Int) {
    init {
        require(index in types.indices) { "No set at $index of ${types.size}" }
    }

    val type: SetType get() = types[index]
    val number: SetNumber get() = setNumbers(types)[index]

    fun withType(type: SetType): SetPlace = copy(types = types.mapIndexed { i, old -> if (i == index) type else old })

    /** For a route: "1.WARMUP.WORK". */
    fun toRoute(): String = (listOf("$index") + types.map { it.name }).joinToString(".")

    companion object {
        /** null = [route] has none. */
        fun fromRoute(route: String?): SetPlace? {
            val parts = route?.split('.') ?: return null
            val types = parts.drop(1).map { SetType.fromName(it) }
            return parts.first().toIntOrNull()?.takeIf { it in types.indices }?.let { SetPlace(types, it) }
        }
    }
}

package com.saiyanstrong.domain.util

/**
 * Supersets in an ordered list of exercises: neighbours with the same group number belong together. Pure.
 * Every function returns a clean list: groups numbered from 1, no group with a single exercise.
 */
class Supersets<T>(private val groupOf: (T) -> Int?, private val withGroup: (T, Int?) -> T) {

    /** What can be done with the exercise at one place in the list. */
    data class Options(val canMoveUp: Boolean, val canMoveDown: Boolean, val canLinkNext: Boolean, val isLinked: Boolean)

    fun clean(items: List<T>): List<T> = join(blocks(items))

    /** The exercises of the superset the one at [index] is in, itself included. */
    fun membersOf(items: List<T>, index: Int): List<T> = blocks(items).let { it[blockAt(it, index)] }

    fun optionsAt(items: List<T>, index: Int): Options {
        val blocks = blocks(items)
        val block = blockAt(blocks, index)
        val isLastOfBlock = index == blocks.take(block + 1).sumOf { it.size } - 1
        return Options(
            canMoveUp = block > 0, canMoveDown = block < blocks.lastIndex,
            canLinkNext = isLastOfBlock && block < blocks.lastIndex, isLinked = blocks[block].size > 1
        )
    }

    /** Moves the exercise, with its whole superset, past the exercise or superset above ([by] = -1) or below (1). */
    fun move(items: List<T>, index: Int, by: Int): List<T> {
        val blocks = blocks(items).toMutableList()
        val from = blockAt(blocks, index)
        if (from + by !in blocks.indices) return items
        blocks.add(from + by, blocks.removeAt(from))
        return join(blocks)
    }

    fun linkWithNext(items: List<T>, index: Int): List<T> {
        val blocks = blocks(items).toMutableList()
        val at = blockAt(blocks, index)
        if (at == blocks.lastIndex) return items
        blocks[at] = blocks[at] + blocks.removeAt(at + 1)
        return join(blocks)
    }

    /** The first of a superset stays above the others; any other goes below them, so the rest stay together. */
    fun unlink(items: List<T>, index: Int): List<T> {
        val blocks = blocks(items).toMutableList()
        val at = blockAt(blocks, index)
        val block = blocks[at]
        if (block.size < 2) return items
        val item = items[index]
        val isFirst = index == blocks.take(at).sumOf { it.size }
        val others = block.filterNot { it === item }
        blocks[at] = if (isFirst) listOf(item) else others
        blocks.add(at + 1, if (isFirst) others else listOf(item))
        return join(blocks)
    }

    /** The list cut into supersets and single exercises. */
    fun blocks(items: List<T>): List<List<T>> {
        val blocks = mutableListOf<MutableList<T>>()
        items.forEach { item ->
            val group = groupOf(item)
            val previous = blocks.lastOrNull()
            if (group != null && previous != null && groupOf(previous.last()) == group) previous += item
            else blocks += mutableListOf(item)
        }
        return blocks
    }

    private fun blockAt(blocks: List<List<T>>, index: Int): Int {
        var end = 0
        return blocks.indexOfFirst { end += it.size; index < end }
    }

    private fun join(blocks: List<List<T>>): List<T> {
        var group = 0
        return blocks.flatMap { block ->
            val number = if (block.size > 1) ++group else null
            block.map { withGroup(it, number) }
        }
    }
}

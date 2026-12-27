package com.zudon.app.domain.util

/** The same [seed] always gives the same numbers, on every phone (mulberry32, as in docs/opening/preview.html). */
class SeededRandom(seed: Int) {
    private var state = seed

    /** 0 inclusive to 1 exclusive. */
    fun next(): Float {
        state += 0x6D2B79F5
        var mixed = (state xor (state ushr 15)) * (1 or state)
        mixed = (mixed + (mixed xor (mixed ushr 7)) * (61 or mixed)) xor mixed
        return ((mixed xor (mixed ushr 14)).toUInt().toDouble() / 4294967296.0).toFloat().coerceAtMost(0.9999999f)
    }
}

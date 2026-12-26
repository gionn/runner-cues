package net.gionn.runnercompanion

object Bpm {
    const val MIN = 120
    const val MAX = 150
    const val STEP = 5

    fun increase(bpm: Int): Int = (bpm + STEP).coerceAtMost(MAX)

    fun decrease(bpm: Int): Int = (bpm - STEP).coerceAtLeast(MIN)
}

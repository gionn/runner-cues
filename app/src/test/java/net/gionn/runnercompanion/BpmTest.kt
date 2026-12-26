package net.gionn.runnercompanion

import org.junit.Assert.assertEquals
import org.junit.Test

class BpmTest {
    @Test
    fun `stepping up from the minimum visits every tempo and stops at the maximum`() {
        val visited = generateSequence(120) { Bpm.increase(it) }.take(9).toList()
        assertEquals(listOf(120, 125, 130, 135, 140, 145, 150, 150, 150), visited)
    }

    @Test
    fun `stepping down from the maximum visits every tempo and stops at the minimum`() {
        val visited = generateSequence(150) { Bpm.decrease(it) }.take(9).toList()
        assertEquals(listOf(150, 145, 140, 135, 130, 125, 120, 120, 120), visited)
    }
}

package net.gionn.runnercues

import org.junit.Assert.assertEquals
import org.junit.Test

class BpmTest {
    @Test
    fun `stepping up from the minimum visits every tempo and stops at the maximum`() {
        val visited = generateSequence(120) { Bpm.increase(it) }.take(19).toList()
        assertEquals((120..200 step 5) + listOf(200, 200), visited)
    }

    @Test
    fun `stepping down from the maximum visits every tempo and stops at the minimum`() {
        val visited = generateSequence(200) { Bpm.decrease(it) }.take(19).toList()
        assertEquals((200 downTo 120 step 5) + listOf(120, 120), visited)
    }
}

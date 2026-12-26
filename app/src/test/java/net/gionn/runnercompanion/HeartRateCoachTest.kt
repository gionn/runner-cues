package net.gionn.runnercompanion

import net.gionn.runnercompanion.Cue.LOST
import net.gionn.runnercompanion.Cue.OK
import net.gionn.runnercompanion.Cue.SLOW_DOWN
import org.junit.Assert.assertEquals
import org.junit.Test

class HeartRateCoachTest {
    private val coach = HeartRateCoach(startMillis = 0)
    private var second = 0

    @Test
    fun `staying over the limit warns after ten seconds and every thirty after that`() {
        assertEquals(listOf(10 to SLOW_DOWN, 40 to SLOW_DOWN, 70 to SLOW_DOWN), run(seconds = 75, bpm = 161))
    }

    @Test
    fun `being at the limit is fine`() {
        assertEquals(emptyList<Any>(), run(seconds = 60, bpm = 160))
    }

    @Test
    fun `a short spike is ignored`() {
        assertEquals(emptyList<Any>(), run(20, 150) + run(8, 175) + run(20, 150))
    }

    @Test
    fun `recovery is confirmed once after ten seconds under the limit`() {
        run(15, 170)
        assertEquals(listOf(25 to OK), run(60, 150))
        assertEquals(listOf(85 to SLOW_DOWN), run(15, 170))
    }

    @Test
    fun `missing readings are announced every thirty seconds until they return`() {
        assertEquals(listOf(30 to LOST, 60 to LOST, 90 to LOST), run(95, bpm = null))
        assertEquals(emptyList<Any>(), run(20, 150))
        assertEquals(1, run(35, bpm = null).count { it.second == LOST })
    }

    @Test
    fun `losing the signal while over the limit replaces the warning`() {
        run(15, 170)
        assertEquals(listOf(LOST, LOST), run(65, bpm = null).map { it.second })
        assertEquals(listOf(90 to SLOW_DOWN), run(15, 170))
    }

    private fun run(seconds: Int, bpm: Int?): List<Pair<Int, Cue>> = buildList {
        repeat(seconds) {
            if (bpm != null) coach.onReading(bpm, second * 1000L)
            coach.tick(limit = 160, nowMillis = second * 1000L)?.let { add(second to it) }
            second++
        }
    }
}

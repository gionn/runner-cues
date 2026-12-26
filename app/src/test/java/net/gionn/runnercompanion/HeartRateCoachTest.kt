package net.gionn.runnercompanion

import net.gionn.runnercompanion.Cue.LOST
import net.gionn.runnercompanion.Cue.OK
import net.gionn.runnercompanion.Cue.SLOW_DOWN
import net.gionn.runnercompanion.Cue.SPEED_UP
import org.junit.Assert.assertEquals
import org.junit.Test

class HeartRateCoachTest {
    private val coach = HeartRateCoach(startMillis = 0)
    private var second = 0
    private var minimum: Int? = null

    @Test
    fun `staying over the limit warns after ten seconds and every thirty after that`() {
        assertEquals(listOf(11 to SLOW_DOWN, 41 to SLOW_DOWN, 71 to SLOW_DOWN), run(seconds = 75, bpm = 161))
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
        assertEquals(listOf(91 to SLOW_DOWN), run(15, 170))
    }

    @Test
    fun `a short signal gap restarts the wait before confirming recovery`() {
        assertEquals(listOf(11 to SLOW_DOWN), run(15, 170))
        assertEquals(emptyList<Any>(), run(1, 150) + run(15, bpm = null))
        assertEquals(listOf(41 to OK), run(15, 150))
    }

    @Test
    fun `an old value repeated from the start is never treated as a reading`() {
        assertEquals(listOf(30 to LOST), run(35, 170, frozen = true))
        assertEquals(null, currentBpm())
        run(2, 150)
        assertEquals(150, currentBpm())
    }

    @Test
    fun `a value that stops changing is lost after thirty seconds`() {
        run(10, 150)
        assertEquals(emptyList<Any>(), run(29, 150, frozen = true))
        assertEquals(150, currentBpm())
        assertEquals(listOf(40 to LOST, 70 to LOST), run(35, 150, frozen = true))
        assertEquals(null, currentBpm())
    }

    @Test
    fun `staying under the minimum warns from the start until back in range`() {
        minimum = 120
        assertEquals(listOf(11 to SPEED_UP, 41 to SPEED_UP), run(45, 110))
        assertEquals(listOf(55 to OK), run(15, 130))
    }

    @Test
    fun `falling from over the maximum to under the minimum changes the warning`() {
        minimum = 120
        assertEquals(listOf(11 to SLOW_DOWN), run(15, 170))
        assertEquals(listOf(25 to SPEED_UP), run(15, 110))
    }

    private fun currentBpm() = coach.currentBpm((second - 1) * 1000L)

    /** A live heart rate wobbles by one without crossing the limit; a frozen one repeats. */
    private fun run(seconds: Int, bpm: Int?, frozen: Boolean = false): List<Pair<Int, Cue>> = buildList {
        repeat(seconds) {
            val wobble = if (frozen || bpm == null) 0 else if (bpm > 160) second % 2 else -(second % 2)
            if (bpm != null) coach.onReading(bpm + wobble, second * 1000L)
            coach.tick(minimum, maximum = 160, nowMillis = second * 1000L)?.let { add(second to it) }
            second++
        }
    }
}

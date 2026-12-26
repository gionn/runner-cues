package net.gionn.runnercompanion

import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClickGeneratorTest {
    private val rate = 48_000

    @Test
    fun `beats land within one sample of their ideal position at every tempo`() {
        for (bpm in 120..150 step 5) {
            val audio = ShortArray(rate * 60)
            ClickGenerator(rate).fill(audio, bpm, 1f)
            val onsets = OnsetDetector().apply { accept(audio) }.onsets
            assertEquals("beats per minute at $bpm", bpm, onsets.size)
            onsets.forEachIndexed { beat, sample ->
                val ideal = beat * 60.0 * rate / bpm
                assertTrue("$bpm BPM beat $beat at $sample, ideal $ideal", abs(sample - ideal) < 1.0)
            }
        }
    }

    @Test
    fun `an hour at a tempo with a fractional interval does not drift`() {
        val generator = ClickGenerator(rate)
        val detector = OnsetDetector()
        val second = ShortArray(rate)
        repeat(3600) {
            generator.fill(second, 145, 1f)
            detector.accept(second)
        }
        assertEquals(145 * 60, detector.onsets.size)
        val lastBeat = 145 * 60 - 1
        assertTrue(abs(detector.onsets.last() - lastBeat * 60.0 * rate / 145) < 1.0)
    }

    @Test
    fun `buffer boundaries do not alter the audio`() {
        val whole = ShortArray(rate * 2)
        ClickGenerator(rate).fill(whole, 135, 1f)

        val generator = ClickGenerator(rate)
        val chunks = List(whole.size / 100) { ShortArray(100).also { generator.fill(it, 135, 1f) } }

        assertTrue(whole.any { it != 0.toShort() })
        assertArrayEquals(whole, chunks.flatMap { it.asList() }.toShortArray())
    }

    @Test
    fun `a tempo change applies from the current beat onwards`() {
        val generator = ClickGenerator(rate)
        val detector = OnsetDetector()
        ShortArray(rate).let { generator.fill(it, 120, 1f); detector.accept(it) }
        ShortArray(rate).let { generator.fill(it, 150, 1f); detector.accept(it) }
        assertEquals(listOf(0L, 24_000L, 48_000L, 67_200L, 86_400L), detector.onsets)
    }

    @Test
    fun `volume scales the click`() {
        fun peak(volume: Float) =
            ShortArray(rate).also { ClickGenerator(rate).fill(it, 120, volume) }.maxOf { abs(it.toInt()) }
        assertEquals(0, peak(0f))
        assertTrue(peak(1f) > Short.MAX_VALUE / 2)
        assertEquals(peak(1f) / 2.0, peak(0.5f).toDouble(), 1.0)
    }
}

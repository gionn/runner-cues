package net.gionn.runnercompanion

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Produces a continuous mono 16-bit click track, one buffer at a time. */
class ClickGenerator(sampleRate: Int) {
    private val click = FloatArray(sampleRate * CLICK_MILLIS / 1000) { i ->
        val seconds = (i + 1).toDouble() / sampleRate
        (sin(2 * PI * CLICK_HZ * seconds) * exp(-seconds * DECAY_PER_SECOND) * Short.MAX_VALUE).toFloat()
    }

    // Integer phase: gains `bpm` per sample and wraps once per beat, so rounding never accumulates.
    private val beatPhase = 60 * sampleRate
    private var phase = beatPhase
    private var clickPosition = click.size

    fun fill(buffer: ShortArray, bpm: Int, volume: Float) {
        for (i in buffer.indices) {
            if (phase >= beatPhase) {
                phase -= beatPhase
                clickPosition = 0
            }
            buffer[i] = if (clickPosition < click.size) (click[clickPosition++] * volume).toInt().toShort() else 0
            phase += bpm
        }
    }

    private companion object {
        const val CLICK_MILLIS = 30
        const val CLICK_HZ = 1_800
        const val DECAY_PER_SECOND = 150.0
    }
}

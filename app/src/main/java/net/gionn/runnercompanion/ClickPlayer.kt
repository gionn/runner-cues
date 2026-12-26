package net.gionn.runnercompanion

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread

/** Streams clicks to the media output. Never requests audio focus, so other apps keep playing. */
class ClickPlayer(@Volatile var bpm: Int, @Volatile var volume: Float, private val onError: () -> Unit) {
    @Volatile
    private var playing = true

    init {
        thread(name = "metronome") { play() }
    }

    fun stop() {
        playing = false
    }

    private fun play() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val track = createTrack()
        val generator = ClickGenerator(SAMPLE_RATE)
        val samples = ShortArray(SAMPLE_RATE / 20)
        val bytes = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        try {
            track.play()
            while (playing) {
                generator.fill(samples, bpm, volume)
                bytes.clear()
                bytes.asShortBuffer().put(samples)
                if (track.write(bytes, bytes.capacity(), AudioTrack.WRITE_BLOCKING) < 0) {
                    if (playing) onError()
                    return
                }
            }
            track.pause()
            track.flush()
        } finally {
            track.release()
        }
    }

    private fun createTrack(): AudioTrack {
        val minimumBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minimumBytes, QUARTER_SECOND_BYTES))
            .build()
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val QUARTER_SECOND_BYTES = SAMPLE_RATE / 4 * 2
    }
}

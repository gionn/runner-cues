package net.gionn.runnercompanion

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/** Follows one band and speaks when the heart rate needs attention. */
class HeartRateMonitor(
    private val context: Context,
    private val settings: Settings,
    val bandAddress: String,
    private val onHeartRate: (Int?) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val coach = HeartRateCoach(SystemClock.elapsedRealtime())
    private val scanner = BandScanner(context, ::onReading)
    private var scanStarted = 0L
    private var canSpeak = false
    private val speech: TextToSpeech = TextToSpeech(context, ::onSpeechReady)

    init {
        startScan()
        handler.postDelayed(::tick, TICK_MILLIS)
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        scanner.stop()
        speech.shutdown()
        onHeartRate(null)
    }

    private fun onReading(address: String, bpm: Int?) {
        if (address != bandAddress || bpm == null) return
        val now = SystemClock.elapsedRealtime()
        coach.onReading(bpm, now)
        onHeartRate(coach.currentBpm(now))
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        onHeartRate(coach.currentBpm(now))
        val cue = coach.tick(settings.activeMinimum, settings.maximumHeartRate, now)
        cue?.let(::speak)
        // Android throttles long scans, and a fresh one also recovers from Bluetooth being switched off and on.
        if (cue == Cue.LOST || now - scanStarted >= RESCAN_MILLIS) startScan()
        handler.postDelayed(::tick, TICK_MILLIS)
    }

    private fun startScan() {
        scanner.stop()
        scanner.start()
        scanStarted = SystemClock.elapsedRealtime()
    }

    private fun onSpeechReady(status: Int) {
        canSpeak = status == TextToSpeech.SUCCESS
        if (!canSpeak) {
            Log.w("HeartRateMonitor", "Text to speech is unavailable: $status")
            return
        }
        speech.setLanguage(Locale.US)
        speech.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
    }

    private fun speak(cue: Cue) {
        if (!canSpeak) return
        val text = when (cue) {
            Cue.SLOW_DOWN -> R.string.say_slow_down
            Cue.SPEED_UP -> R.string.say_speed_up
            Cue.OK -> R.string.say_ok
            Cue.LOST -> R.string.say_lost
        }
        speech.speak(context.getString(text), TextToSpeech.QUEUE_FLUSH, null, cue.name)
    }

    private companion object {
        const val TICK_MILLIS = 1_000L
        const val RESCAN_MILLIS = 5 * 60_000L
    }
}

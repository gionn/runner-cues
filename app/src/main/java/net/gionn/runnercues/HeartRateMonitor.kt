package net.gionn.runnercues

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
    private val log = SessionLog(context)
    private val scanner = BandScanner(context, onProblem = log::write, onReading = ::onReading)
    private var lastBroadcast: Long? = null
    private var lastReading: Long? = null
    private var lost = false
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
        log.write("Monitoring stopped")
        onHeartRate(null)
    }

    private fun onReading(address: String, bpm: Int?) {
        if (address != bandAddress) return
        val now = SystemClock.elapsedRealtime()
        lastBroadcast = now
        if (bpm == null) return
        lastReading = now
        val previousChange = coach.lastChange
        coach.onReading(bpm, now)
        if (lost && coach.lastChange != previousChange) {
            lost = false
            log.write("Back: ${previousChange?.let { "${seconds(it, now)} s since the previous change" } ?: "first change"}")
        }
        onHeartRate(coach.currentBpm(now))
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        onHeartRate(coach.currentBpm(now))
        val cue = coach.tick(settings.activeMinimum, settings.maximumHeartRate, now)
        cue?.let { speak(it, now) }
        val warnedLost = cue == Cue.LOST || cue == Cue.STUCK
        if (warnedLost) {
            lost = true
            log.write(
                "Lost: last broadcast ${ago(lastBroadcast, now)}, last reading ${ago(lastReading, now)}, " +
                    "last change ${ago(coach.lastChange, now)}",
            )
        }
        // Android throttles long scans, and a fresh one also recovers from Bluetooth being switched off and on.
        if (warnedLost || now - scanStarted >= RESCAN_MILLIS) startScan()
        handler.postDelayed(::tick, TICK_MILLIS)
    }

    private fun ago(since: Long?, now: Long) = since?.let { "${seconds(it, now)} s ago" } ?: "never"

    private fun seconds(since: Long, now: Long) = (now - since) / 1_000

    private fun startScan() {
        log.write("Starting scan")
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

    private fun speak(cue: Cue, now: Long) {
        if (!canSpeak) return
        val text = when (cue) {
            Cue.SLOW_DOWN -> R.string.say_slow_down
            Cue.SPEED_UP -> R.string.say_speed_up
            Cue.OK -> R.string.say_ok
            Cue.STUCK -> R.string.say_stuck
            Cue.LOST -> R.string.say_lost
            Cue.BACK -> R.string.say_back
        }
        val tensOfSeconds = coach.unchangedMillis(now) / 10_000 * 10
        speech.speak(context.getString(text, tensOfSeconds), TextToSpeech.QUEUE_FLUSH, null, cue.name)
    }

    private companion object {
        const val TICK_MILLIS = 1_000L
        const val RESCAN_MILLIS = 5 * 60_000L
    }
}

package net.gionn.runnercues

enum class Cue { SLOW_DOWN, SPEED_UP, OK, LOST }

/** The cue that fits a live heart rate; [Cue.OK] means in range. */
fun cueFor(bpm: Int, minimum: Int?, maximum: Int): Cue = when {
    bpm > maximum -> Cue.SLOW_DOWN
    minimum != null && bpm < minimum -> Cue.SPEED_UP
    else -> Cue.OK
}

/**
 * Decides when to speak, from heart rate readings and a clock supplied by the caller.
 * Bands repeat their last value when they stop measuring, so only a changing value counts as live.
 */
class HeartRateCoach(private val startMillis: Long) {
    private var bpm: Int? = null
    private var lastReading = startMillis
    var lastChange: Long? = null
        private set
    private var zone: Cue? = null
    private var zoneSince = startMillis
    private var warned: Cue? = null
    private var lastWarning: Long? = null
    private var lastLost: Long? = null

    fun onReading(bpm: Int, nowMillis: Long) {
        if (this.bpm != null && this.bpm != bpm) {
            lastChange = nowMillis
            lastLost = null
        }
        this.bpm = bpm
        lastReading = nowMillis
    }

    fun currentBpm(nowMillis: Long): Int? {
        val changed = lastChange ?: return null
        return bpm.takeIf { nowMillis - lastReading < STALE_MILLIS && nowMillis - changed < LOST_MILLIS }
    }

    fun tick(minimum: Int?, maximum: Int, nowMillis: Long): Cue? {
        fun elapsed(since: Long?, millis: Long) = since == null || nowMillis - since >= millis

        val current = currentBpm(nowMillis)
        if (current == null) {
            zone = null
            if (!elapsed(lastChange ?: startMillis, LOST_MILLIS)) return null
            lastWarning = null
            if (!elapsed(lastLost, REPEAT_MILLIS)) return null
            lastLost = nowMillis
            return Cue.LOST
        }
        val cue = cueFor(current, minimum, maximum)
        if (cue != zone) {
            zone = cue
            zoneSince = nowMillis
        }
        if (!elapsed(zoneSince, SETTLE_MILLIS)) return null
        if (cue == Cue.OK) {
            if (lastWarning == null) return null
            lastWarning = null
            return Cue.OK
        }
        if (cue == warned && !elapsed(lastWarning, REPEAT_MILLIS)) return null
        warned = cue
        lastWarning = nowMillis
        return cue
    }

    private companion object {
        const val STALE_MILLIS = 10_000L
        const val SETTLE_MILLIS = 10_000L
        const val LOST_MILLIS = 30_000L
        const val REPEAT_MILLIS = 30_000L
    }
}

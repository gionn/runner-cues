package net.gionn.runnercues

enum class Cue { SLOW_DOWN, SPEED_UP, OK, STUCK, LOST, BACK }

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
    private var firstReading: Long? = null
    var lastReading: Long? = null
        private set
    var lastChange: Long? = null
        private set
    private var zone: Cue? = null
    private var zoneSince = startMillis
    private var warned: Cue? = null
    private var lastWarning: Long? = null
    private var lastLost: Long? = null
    private var returned = false

    /** Returns whether this reading ends a loss that was announced. */
    fun onReading(bpm: Int, nowMillis: Long): Boolean {
        val changed = this.bpm != null && this.bpm != bpm
        val endsLoss = changed && lastLost != null
        if (changed) {
            lastChange = nowMillis
            lastLost = null
        }
        if (endsLoss) returned = true
        if (firstReading == null) firstReading = nowMillis
        this.bpm = bpm
        lastReading = nowMillis
        return endsLoss
    }

    fun unchangedMillis(nowMillis: Long): Long = nowMillis - (lastChange ?: firstReading ?: startMillis)

    fun currentBpm(nowMillis: Long): Int? {
        val read = lastReading ?: return null
        val changed = lastChange ?: return null
        return bpm.takeIf { nowMillis - read < STALE_MILLIS && nowMillis - changed < FROZEN_MILLIS }
    }

    fun tick(minimum: Int?, maximum: Int, nowMillis: Long): Cue? {
        fun elapsed(since: Long?, millis: Long) = since == null || nowMillis - since >= millis

        val current = currentBpm(nowMillis)
        if (current == null) {
            zone = null
            val silent = elapsed(lastReading ?: startMillis, SILENT_MILLIS)
            val frozen = unchangedMillis(nowMillis) >= FROZEN_MILLIS
            if (!silent && !frozen) return null
            lastWarning = null
            if (!elapsed(lastLost, REPEAT_MILLIS)) return null
            lastLost = nowMillis
            return if (silent) Cue.LOST else Cue.STUCK
        }
        val cue = cueFor(current, minimum, maximum)
        if (cue != zone) {
            zone = cue
            zoneSince = nowMillis
        }
        if (returned) {
            returned = false
            return Cue.BACK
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
        const val SILENT_MILLIS = 30_000L

        // A worn band was seen repeating one value for 47 seconds.
        const val FROZEN_MILLIS = 60_000L
        const val REPEAT_MILLIS = 30_000L
    }
}

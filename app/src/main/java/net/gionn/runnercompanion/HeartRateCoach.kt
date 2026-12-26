package net.gionn.runnercompanion

enum class Cue { SLOW_DOWN, OK, LOST }

/**
 * Decides when to speak, from heart rate readings and a clock supplied by the caller.
 * Bands repeat their last value when they stop measuring, so only a changing value counts as live.
 */
class HeartRateCoach(private val startMillis: Long) {
    private var bpm: Int? = null
    private var lastReading = startMillis
    private var lastChange: Long? = null
    private var overSince: Long? = null
    private var underSince: Long? = null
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

    fun tick(limit: Int, nowMillis: Long): Cue? {
        fun elapsed(since: Long?, millis: Long) = since == null || nowMillis - since >= millis

        val current = currentBpm(nowMillis)
        if (current == null) {
            overSince = null
            underSince = null
            if (!elapsed(lastChange ?: startMillis, LOST_MILLIS)) return null
            lastWarning = null
            if (!elapsed(lastLost, REPEAT_MILLIS)) return null
            lastLost = nowMillis
            return Cue.LOST
        }
        if (current > limit) {
            underSince = null
            val since = overSince ?: nowMillis.also { overSince = it }
            if (!elapsed(since, SETTLE_MILLIS) || !elapsed(lastWarning, REPEAT_MILLIS)) return null
            lastWarning = nowMillis
            return Cue.SLOW_DOWN
        }
        overSince = null
        if (lastWarning == null) return null
        val since = underSince ?: nowMillis.also { underSince = it }
        if (!elapsed(since, SETTLE_MILLIS)) return null
        underSince = null
        lastWarning = null
        return Cue.OK
    }

    private companion object {
        const val STALE_MILLIS = 10_000L
        const val SETTLE_MILLIS = 10_000L
        const val LOST_MILLIS = 30_000L
        const val REPEAT_MILLIS = 30_000L
    }
}

package net.gionn.runnercompanion

enum class Cue { SLOW_DOWN, OK, LOST }

/** Decides when to speak, from heart rate readings and a clock supplied by the caller. */
class HeartRateCoach(startMillis: Long) {
    private var bpm: Int? = null
    private var lastReading = startMillis
    private var overSince: Long? = null
    private var underSince: Long? = null
    private var lastWarning: Long? = null
    private var lastLost: Long? = null

    fun onReading(bpm: Int, nowMillis: Long) {
        this.bpm = bpm
        lastReading = nowMillis
        lastLost = null
    }

    fun currentBpm(nowMillis: Long): Int? = bpm.takeIf { nowMillis - lastReading < STALE_MILLIS }

    fun tick(limit: Int, nowMillis: Long): Cue? {
        fun elapsed(since: Long?, millis: Long) = since == null || nowMillis - since >= millis

        val silence = nowMillis - lastReading
        if (silence >= STALE_MILLIS) {
            overSince = null
            underSince = null
            if (silence < REPEAT_MILLIS) return null
            lastWarning = null
            if (!elapsed(lastLost, REPEAT_MILLIS)) return null
            lastLost = nowMillis
            return Cue.LOST
        }
        if ((bpm ?: 0) > limit) {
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
        const val REPEAT_MILLIS = 30_000L
    }
}

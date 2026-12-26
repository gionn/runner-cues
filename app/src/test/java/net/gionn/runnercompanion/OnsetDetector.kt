package net.gionn.runnercompanion

/** Records the sample index of each sound that follows a stretch of silence. */
class OnsetDetector {
    val onsets = mutableListOf<Long>()
    private var position = 0L
    private var silence = Int.MAX_VALUE

    fun accept(audio: ShortArray) {
        for (sample in audio) {
            if (sample.toInt() != 0) {
                if (silence >= 1_000) onsets += position
                silence = 0
            } else if (silence < Int.MAX_VALUE) {
                silence++
            }
            position++
        }
    }
}

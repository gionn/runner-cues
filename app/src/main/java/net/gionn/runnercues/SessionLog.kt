package net.gionn.runnercues

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Records why the heart rate was lost, in one file per monitoring session. Never holds heart rates. */
class SessionLog(context: Context) {
    // External storage, because adb cannot read the internal storage of a release build.
    private val file = directory(context)?.let { File(it, "${now("yyyy-MM-dd_HH-mm-ss-SSS")}.log") }

    init {
        write("Monitoring started")
        file?.parentFile?.listFiles { other -> other.extension == "log" }.orEmpty()
            .sortedDescending()
            .drop(MAX_SESSIONS)
            .forEach { it.delete() }
    }

    fun write(event: String) {
        try {
            file?.appendText("${now("HH:mm:ss")} $event\n")
        } catch (e: IOException) {
            Log.w("SessionLog", "Could not write the session log", e)
        }
    }

    companion object {
        private const val MAX_SESSIONS = 5

        fun directory(context: Context): File? = context.getExternalFilesDir("heart-rate-logs")

        private fun now(pattern: String): String = DateTimeFormatter.ofPattern(pattern, Locale.ROOT)
            .format(Instant.ofEpochMilli(System.currentTimeMillis()).atZone(ZoneId.systemDefault()))
    }
}

package net.gionn.runnercompanion

import android.content.Context
import android.content.SharedPreferences

class Settings(context: Context) {
    private val preferences = context.getSharedPreferences("metronome", Context.MODE_PRIVATE)

    var bpm: Int
        get() = preferences.getInt("bpm", Bpm.MIN)
        set(value) = preferences.edit().putInt("bpm", value).apply()

    var volume: Float
        get() = preferences.getFloat("volume", 0.7f)
        set(value) = preferences.edit().putFloat("volume", value).apply()

    fun startsWithWorkout(feature: Feature) = preferences.getBoolean(workoutKey(feature), false)

    fun setStartsWithWorkout(feature: Feature, enabled: Boolean) =
        preferences.edit().putBoolean(workoutKey(feature), enabled).apply()

    private fun workoutKey(feature: Feature) = when (feature) {
        Feature.METRONOME -> "autostart"
        Feature.HEART_RATE -> "heartRateAutostart"
    }

    var heartRateLimit: Int
        get() = preferences.getInt("heartRateLimit", 160)
        set(value) = preferences.edit().putInt("heartRateLimit", value).apply()

    var bandAddress: String?
        get() = preferences.getString("bandAddress", null)
        set(value) = preferences.edit().putString("bandAddress", value).apply()

    /** The caller must keep [listener] referenced: SharedPreferences only holds it weakly. */
    fun observe(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        preferences.registerOnSharedPreferenceChangeListener(listener)

    fun stopObserving(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
}

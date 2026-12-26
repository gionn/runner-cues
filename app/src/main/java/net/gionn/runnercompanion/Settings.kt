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

    var autostart: Boolean
        get() = preferences.getBoolean("autostart", false)
        set(value) = preferences.edit().putBoolean("autostart", value).apply()

    /** The caller must keep [listener] referenced: SharedPreferences only holds it weakly. */
    fun observe(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        preferences.registerOnSharedPreferenceChangeListener(listener)

    fun stopObserving(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
}

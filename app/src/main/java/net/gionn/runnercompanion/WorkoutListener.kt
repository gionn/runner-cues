package net.gionn.runnercompanion

import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/** Runs the metronome while a fitness app shows its workout notification. */
class WorkoutListener : NotificationListenerService() {
    private var workoutKey: String? = null

    override fun onListenerConnected() {
        // Adopt a workout already in progress without starting: the runner may have stopped the metronome.
        workoutKey = activeNotifications?.firstOrNull(::isWorkout)?.key
    }

    override fun onNotificationPosted(notification: StatusBarNotification) {
        if (!isWorkout(notification) || notification.key == workoutKey) return
        workoutKey = notification.key
        if (!Settings(this).autostart) return
        try {
            startForegroundService(MetronomeService.workoutIntent(this))
        } catch (e: IllegalStateException) {
            Log.w("WorkoutListener", "Android refused to start the metronome in the background", e)
        }
    }

    override fun onNotificationRemoved(notification: StatusBarNotification) {
        if (notification.key != workoutKey) return
        workoutKey = null
        if (MetronomeService.startedByWorkout) stopService(Intent(this, MetronomeService::class.java))
    }

    private fun isWorkout(notification: StatusBarNotification) = notification.isOngoing &&
        WorkoutSignal(notification.packageName, notification.notification.channelId) in SIGNALS

    private data class WorkoutSignal(val packageName: String, val channelId: String?)

    private companion object {
        val SIGNALS = setOf(WorkoutSignal("com.xiaomi.wearable", "com.xiaomi.wearable-location"))
    }
}

package net.gionn.runnercompanion

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/** Runs the features set to follow workouts while a fitness app shows its workout notification. */
class WorkoutListener : NotificationListenerService() {
    private var workoutKey: String? = null

    override fun onListenerConnected() {
        // Adopt a workout already in progress without starting: the runner may have stopped it.
        workoutKey = activeNotifications?.firstOrNull(::isWorkout)?.key
    }

    override fun onNotificationPosted(notification: StatusBarNotification) {
        if (!isWorkout(notification) || notification.key == workoutKey) return
        workoutKey = notification.key
        val settings = Settings(this)
        val features = Feature.entries.filter(settings::startsWithWorkout).toMutableSet()
        if (settings.bandAddress == null) features -= Feature.HEART_RATE
        if (features.isEmpty()) return
        try {
            RunService.start(this, features, byWorkout = true)
        } catch (e: IllegalStateException) {
            Log.w("WorkoutListener", "Android refused to start in the background", e)
        }
    }

    override fun onNotificationRemoved(notification: StatusBarNotification) {
        if (notification.key != workoutKey) return
        workoutKey = null
        val features = RunService.startedByWorkout
        if (features.isNotEmpty()) RunService.stop(this, features)
    }

    private fun isWorkout(notification: StatusBarNotification) = notification.isOngoing &&
        WorkoutSignal(notification.packageName, notification.notification.channelId) in SIGNALS

    private data class WorkoutSignal(val packageName: String, val channelId: String?)

    private companion object {
        val SIGNALS = setOf(WorkoutSignal("com.xiaomi.wearable", "com.xiaomi.wearable-location"))
    }
}

package net.gionn.runnercompanion

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MetronomeService : Service() {
    private lateinit var settings: Settings
    private lateinit var wakeLock: PowerManager.WakeLock
    private var player: ClickPlayer? = null

    private val headphonesDisconnected = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = stopSelf()
    }

    private val settingsChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        player?.let {
            it.volume = settings.volume
            if (it.bpm != settings.bpm) {
                it.bpm = settings.bpm
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "runnercompanion:metronome")
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW),
        )
        registerReceiver(headphonesDisconnected, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        settings.observe(settingsChanged)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
        } else {
            startForeground(NOTIFICATION_ID, notification())
            if (player == null) {
                wakeLock.acquire(MAX_RUN_MILLIS)
                player = ClickPlayer(settings.bpm, settings.volume, onError = ::stopSelf)
                startedByWorkout = intent?.action == ACTION_WORKOUT
                running = true
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        settings.stopObserving(settingsChanged)
        unregisterReceiver(headphonesDisconnected)
        player?.stop()
        if (wakeLock.isHeld) wakeLock.release()
        running = false
        startedByWorkout = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, MetronomeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_metronome)
            .setContentTitle(getString(R.string.notification_title, settings.bpm))
            .setContentIntent(open)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(null, getString(R.string.stop), stop).build())
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                }
            }
            .build()
    }

    companion object {
        var running by mutableStateOf(false)
            private set

        var startedByWorkout = false
            private set

        fun workoutIntent(context: Context): Intent =
            Intent(context, MetronomeService::class.java).setAction(ACTION_WORKOUT)

        private const val ACTION_WORKOUT = "net.gionn.runnercompanion.WORKOUT"
        private const val ACTION_STOP = "net.gionn.runnercompanion.STOP"
        private const val CHANNEL_ID = "metronome"
        private const val NOTIFICATION_ID = 1
        private const val MAX_RUN_MILLIS = 12 * 60 * 60 * 1000L
    }
}

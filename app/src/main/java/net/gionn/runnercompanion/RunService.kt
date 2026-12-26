package net.gionn.runnercompanion

import android.Manifest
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
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Feature(@param:StringRes val label: Int, @param:StringRes val stopLabel: Int, @param:DrawableRes val icon: Int) {
    METRONOME(R.string.tab_metronome, R.string.stop_metronome, R.drawable.ic_metronome),
    HEART_RATE(R.string.tab_heart_rate, R.string.stop_heart_rate, R.drawable.ic_heart),
}

/** Keeps the metronome, the heart rate monitor or both running with the screen locked. */
class RunService : Service() {
    private lateinit var settings: Settings
    private lateinit var wakeLock: PowerManager.WakeLock
    private var player: ClickPlayer? = null
    private var monitor: HeartRateMonitor? = null

    private val headphonesDisconnected = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = stopFeatures(setOf(Feature.METRONOME))
    }

    private val settingsChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        player?.volume = settings.volume
        if (key == "volume") return@OnSharedPreferenceChangeListener
        player?.bpm = settings.bpm
        if (Feature.HEART_RATE in active && settings.bandAddress != monitor?.bandAddress) {
            if (settings.bandAddress == null) stopFeatures(setOf(Feature.HEART_RATE)) else startMonitor()
        }
        if (active.isNotEmpty()) updateNotification()
    }
    private var shownTexts = emptyList<String>()

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "runnercompanion:run")
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW),
        )
        registerReceiver(headphonesDisconnected, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        settings.observe(settingsChanged)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val features = intent?.getStringArrayExtra(EXTRA_FEATURES).orEmpty().map(Feature::valueOf).toSet()
        if (intent?.action == ACTION_START) {
            startFeatures(features, intent.getBooleanExtra(EXTRA_BY_WORKOUT, false))
        } else {
            stopFeatures(features)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        settings.stopObserving(settingsChanged)
        unregisterReceiver(headphonesDisconnected)
        player?.stop()
        monitor?.stop()
        if (wakeLock.isHeld) wakeLock.release()
        active = emptySet()
        startedByWorkout = emptySet()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startFeatures(features: Set<Feature>, byWorkout: Boolean) {
        val starting = features - active
        active += starting
        if (byWorkout) startedByWorkout += starting
        showInForeground()
        if (!wakeLock.isHeld) wakeLock.acquire(MAX_RUN_MILLIS)
        if (Feature.METRONOME in starting) {
            player = ClickPlayer(settings.bpm, settings.volume, onError = {
                Handler(Looper.getMainLooper()).post { stopFeatures(setOf(Feature.METRONOME)) }
            })
        }
        if (Feature.HEART_RATE in starting) startMonitor()
    }

    private fun stopFeatures(features: Set<Feature>) {
        if (Feature.METRONOME in features) {
            player?.stop()
            player = null
        }
        if (Feature.HEART_RATE in features) {
            monitor?.stop()
            monitor = null
        }
        active -= features
        startedByWorkout -= features
        if (active.isEmpty()) stopSelf() else showInForeground()
    }

    private fun startMonitor() {
        monitor?.stop()
        monitor = settings.bandAddress?.let { band -> HeartRateMonitor(this, settings, band) { heartRate = it } }
    }

    private fun showInForeground() {
        shownTexts = texts()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification())
            return
        }
        // Android rejects the connected device type unless the app may use Bluetooth.
        val canScan = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        val device = if (Feature.HEART_RATE in active && canScan) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            0
        }
        val media = if (Feature.METRONOME in active || device == 0) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        startForeground(NOTIFICATION_ID, notification(), device or media)
    }

    private fun updateNotification() {
        val texts = texts()
        if (texts == shownTexts) return
        shownTexts = texts
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
    }

    private fun texts() = active.sorted().map {
        when (it) {
            Feature.METRONOME -> getString(R.string.notification_metronome, settings.bpm)
            Feature.HEART_RATE -> settings.activeMinimum
                ?.let { getString(R.string.notification_heart_rate_range, it, settings.maximumHeartRate) }
                ?: getString(R.string.notification_heart_rate, settings.maximumHeartRate)
        }
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_metronome)
            .setContentTitle(shownTexts.firstOrNull())
            .setContentText(shownTexts.getOrNull(1))
            .setContentIntent(open)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        active.sorted().forEach { feature ->
            val label = if (active.size == 1) R.string.stop else feature.stopLabel
            val stop = PendingIntent.getService(
                this, feature.ordinal, intent(this, ACTION_STOP, setOf(feature)), PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(Notification.Action.Builder(null, getString(label), stop).build())
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    companion object {
        var active by mutableStateOf(emptySet<Feature>())
            private set

        var heartRate by mutableStateOf<Int?>(null)
            private set

        var startedByWorkout = emptySet<Feature>()
            private set

        fun start(context: Context, features: Set<Feature>, byWorkout: Boolean = false) {
            context.startForegroundService(
                intent(context, ACTION_START, features).putExtra(EXTRA_BY_WORKOUT, byWorkout),
            )
        }

        /** Call only while a feature is active: Android refuses other service starts from the background. */
        fun stop(context: Context, features: Set<Feature>) {
            context.startService(intent(context, ACTION_STOP, features))
        }

        private fun intent(context: Context, action: String, features: Set<Feature>) =
            Intent(context, RunService::class.java).setAction(action)
                .putExtra(EXTRA_FEATURES, features.map { it.name }.toTypedArray())

        private const val ACTION_START = "net.gionn.runnercompanion.START"
        private const val ACTION_STOP = "net.gionn.runnercompanion.STOP"
        private const val EXTRA_FEATURES = "features"
        private const val EXTRA_BY_WORKOUT = "byWorkout"
        private const val CHANNEL_ID = "metronome"
        private const val NOTIFICATION_ID = 1
        private const val MAX_RUN_MILLIS = 12 * 60 * 60 * 1000L
    }
}

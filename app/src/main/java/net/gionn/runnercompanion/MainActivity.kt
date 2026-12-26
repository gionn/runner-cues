package net.gionn.runnercompanion

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings as SystemSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat

class MainActivity : ComponentActivity() {
    private lateinit var settings: Settings
    private var autostart by mutableStateOf(emptySet<Feature>())
    private var pendingStart = Feature.METRONOME

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { RunService.start(this, setOf(pendingStart)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = AudioManager.STREAM_MUSIC
        settings = Settings(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                AppScreen(
                    settings = settings,
                    runControl = ::runControl,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshAutostart()
    }

    private fun refreshAutostart() {
        autostart = if (canSeeWorkouts()) Feature.entries.filter(settings::startsWithWorkout).toSet() else emptySet()
    }

    private fun onAutostartChanged(feature: Feature, enabled: Boolean) {
        settings.setStartsWithWorkout(feature, enabled)
        refreshAutostart()
        if (enabled && feature !in autostart) startActivity(workoutAccessIntent())
    }

    private fun canSeeWorkouts() = packageName in NotificationManagerCompat.getEnabledListenerPackages(this)

    private fun workoutAccessIntent() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            SystemSettings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(this, WorkoutListener::class.java).flattenToString(),
        )
    } else {
        Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

    private fun runControl(feature: Feature) = RunControl(
        running = feature in RunService.active,
        onStart = { onStartClicked(feature) },
        onStop = { RunService.stop(this, setOf(feature)) },
        autostart = feature in autostart,
        onAutostartChange = { onAutostartChanged(feature, it) },
    )

    private fun onStartClicked(feature: Feature) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (canNotify) {
            RunService.start(this, setOf(feature))
        } else {
            pendingStart = feature
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun AppScreen(
    settings: Settings,
    runControl: (Feature) -> RunControl,
) {
    var tab by rememberSaveable { mutableStateOf(Feature.METRONOME) }
    Scaffold(
        bottomBar = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                NavigationBar {
                    Feature.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { Icon(painterResource(it.icon), contentDescription = null) },
                            label = { Text(stringResource(it.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        val run = runControl(tab)
        if (tab == Feature.HEART_RATE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            HeartRateScreen(settings, RunService.heartRate, run, modifier)
        } else {
            MetronomeScreen(settings, run, modifier)
        }
    }
}

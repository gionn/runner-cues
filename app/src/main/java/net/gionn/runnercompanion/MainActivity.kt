package net.gionn.runnercompanion

import android.Manifest
import android.app.NotificationManager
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private lateinit var settings: Settings
    private var autostart by mutableStateOf(false)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { startMetronome() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = AudioManager.STREAM_MUSIC
        settings = Settings(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    MetronomeScreen(
                        settings, MetronomeService.running, autostart,
                        ::onStartClicked, ::stopMetronome, ::onAutostartChanged,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        autostart = settings.autostart && canSeeWorkouts()
    }

    private fun onAutostartChanged(enabled: Boolean) {
        settings.autostart = enabled
        autostart = enabled && canSeeWorkouts()
        if (enabled && !autostart) startActivity(workoutAccessIntent())
    }

    private fun canSeeWorkouts() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(this, WorkoutListener::class.java))
    } else {
        SystemSettings.Secure.getString(contentResolver, "enabled_notification_listeners")
            .orEmpty().contains(packageName)
    }

    private fun workoutAccessIntent() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            SystemSettings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(this, WorkoutListener::class.java).flattenToString(),
        )
    } else {
        Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }

    private fun onStartClicked() {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (canNotify) startMetronome() else notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun startMetronome() {
        startForegroundService(Intent(this, MetronomeService::class.java))
    }

    private fun stopMetronome() {
        stopService(Intent(this, MetronomeService::class.java))
    }
}

@Composable
private fun MetronomeScreen(
    settings: Settings,
    running: Boolean,
    autostart: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onAutostartChange: (Boolean) -> Unit,
) {
    var bpm by remember { mutableIntStateOf(settings.bpm) }
    var volume by remember { mutableFloatStateOf(settings.volume) }

    fun changeBpm(value: Int) {
        bpm = value
        settings.bpm = value
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(bpm.toString(), fontSize = 120.sp, lineHeight = 120.sp)
            Text(stringResource(R.string.bpm_unit), style = MaterialTheme.typography.titleLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            StepButton("−${Bpm.STEP}", stringResource(R.string.bpm_decrease), bpm > Bpm.MIN) {
                changeBpm(Bpm.decrease(bpm))
            }
            StepButton("+${Bpm.STEP}", stringResource(R.string.bpm_increase), bpm < Bpm.MAX) {
                changeBpm(Bpm.increase(bpm))
            }
        }
        Button(
            onClick = if (running) onStop else onStart,
            modifier = Modifier.fillMaxWidth().height(112.dp),
        ) {
            Text(stringResource(if (running) R.string.stop else R.string.start), fontSize = 36.sp)
        }
        Column(Modifier.fillMaxWidth()) {
            val label = stringResource(R.string.click_volume)
            Text(label)
            Slider(
                value = volume,
                onValueChange = {
                    volume = it
                    settings.volume = it
                },
                modifier = Modifier.semantics { contentDescription = label },
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = autostart, role = Role.Switch, onValueChange = onAutostartChange),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.autostart), Modifier.weight(1f))
            Switch(checked = autostart, onCheckedChange = null)
        }
    }
}

@Composable
private fun StepButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(width = 128.dp, height = 88.dp).semantics { contentDescription = description },
    ) {
        Text(text, fontSize = 32.sp)
    }
}

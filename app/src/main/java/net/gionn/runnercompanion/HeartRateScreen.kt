package net.gionn.runnercompanion

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val LOWEST_MINIMUM = 60
private const val LOWEST_MAXIMUM = 100
private const val HIGHEST_MAXIMUM = 200
private const val LIMIT_GAP = 10
private const val LIMIT_STEP = 5
private val BELOW_MINIMUM = Color(0xFF8AB4F8)

private class Phase(@param:StringRes val label: Int, val color: Color = Color.Unspecified)

@OptIn(ExperimentalMaterial3Api::class)
@RequiresApi(Build.VERSION_CODES.S)
@Composable
fun HeartRateScreen(
    settings: Settings,
    heartRate: Int?,
    run: RunControl,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var band by remember { mutableStateOf(settings.bandAddress) }
    var maximum by remember { mutableIntStateOf(settings.maximumHeartRate) }
    var minimum by remember { mutableIntStateOf(settings.minimumHeartRate) }
    var minimumEnabled by remember { mutableStateOf(settings.minimumEnabled) }
    var showSettings by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var startOncePicked by remember { mutableStateOf(false) }
    val scanPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        picking = it
    }

    fun chooseBand(address: String?) {
        band = address
        settings.bandAddress = address
        picking = false
        if (address != null && startOncePicked) run.onStart()
    }

    fun pickBand(thenStart: Boolean = false) {
        startOncePicked = thenStart
        showSettings = false
        val granted = context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
        if (granted == PackageManager.PERMISSION_GRANTED) picking = true
        else scanPermission.launch(Manifest.permission.BLUETOOTH_SCAN)
    }

    if (picking) {
        BandPicker(onPicked = ::chooseBand, onDismiss = { picking = false })
    }

    fun changeMaximum(value: Int) {
        maximum = value
        settings.maximumHeartRate = value
    }

    fun changeMinimum(value: Int) {
        minimum = value
        settings.minimumHeartRate = value
    }

    fun enableMinimum(enabled: Boolean) {
        if (enabled) changeMinimum(minimum.coerceAtMost(maximum - LIMIT_GAP))
        minimumEnabled = enabled
        settings.minimumEnabled = enabled
    }

    val activeMinimum = minimum.takeIf { minimumEnabled }
    val lowestMaximum = maxOf(LOWEST_MAXIMUM, (activeMinimum ?: 0) + LIMIT_GAP)

    val phase = when {
        !run.running -> null
        heartRate == null -> Phase(R.string.phase_waiting)
        else -> when (cueFor(heartRate, activeMinimum, maximum)) {
            Cue.SLOW_DOWN -> Phase(R.string.phase_above, MaterialTheme.colorScheme.error)
            Cue.SPEED_UP -> Phase(R.string.phase_below, BELOW_MINIMUM)
            else -> Phase(R.string.phase_in_range)
        }
    }

    DialScreen(
        number = heartRate?.toString() ?: "--",
        caption = phase?.let { stringResource(it.label) }.orEmpty(),
        run = run.copy(onStart = { if (band == null) pickBand(thenStart = true) else run.onStart() }),
        modifier = modifier,
        color = phase?.color ?: Color.Unspecified,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LimitRow(
                R.drawable.ic_maximum, R.string.maximum, R.string.maximum_decrease, R.string.maximum_increase,
                value = maximum, range = lowestMaximum..HIGHEST_MAXIMUM, onChange = ::changeMaximum,
            )
            if (minimumEnabled) {
                LimitRow(
                    R.drawable.ic_minimum, R.string.minimum, R.string.minimum_decrease, R.string.minimum_increase,
                    value = minimum, range = LOWEST_MINIMUM..maximum - LIMIT_GAP, onChange = ::changeMinimum,
                )
            }
        }
        TextButton(onClick = { showSettings = true }) { Text(stringResource(R.string.settings)) }
    }

    if (showSettings) {
        ModalBottomSheet(onDismissRequest = { showSettings = false }) {
            Column(
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SwitchRow(stringResource(R.string.minimum_heart_rate), minimumEnabled, ::enableMinimum)
                AutostartSwitch(run)
                BandRow(band, onPick = { pickBand() }, onForget = { chooseBand(null) })
            }
        }
    }
}

@Composable
private fun LimitRow(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    @StringRes decrease: Int,
    @StringRes increase: Int,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    val description = stringResource(label, value)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(32.dp))
        Text(
            text = value.toString(),
            modifier = Modifier.weight(1f).semantics { contentDescription = description },
            fontSize = 32.sp,
        )
        val size = Modifier.size(width = 88.dp, height = 64.dp)
        StepButton("−$LIMIT_STEP", stringResource(decrease), value > range.first, 24.sp, size) {
            onChange(value - LIMIT_STEP)
        }
        StepButton("+$LIMIT_STEP", stringResource(increase), value < range.last, 24.sp, size) {
            onChange(value + LIMIT_STEP)
        }
    }
}

@Composable
private fun BandRow(address: String?, onPick: () -> Unit, onForget: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (address == null) stringResource(R.string.band_none) else bandName(address), Modifier.weight(1f))
        TextButton(onClick = onPick) {
            Text(stringResource(if (address == null) R.string.band_choose else R.string.band_change))
        }
        if (address != null) TextButton(onClick = onForget) { Text(stringResource(R.string.band_forget)) }
    }
}

@Composable
private fun bandName(address: String) = stringResource(R.string.band_name, address.replace(":", "").takeLast(4))

@Composable
private fun BandPicker(onPicked: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val bands = remember { mutableStateMapOf<String, Int?>() }
    DisposableEffect(Unit) {
        val scanner = BandScanner(context) { address, bpm -> bands[address] = bpm }
        scanner.start()
        onDispose { scanner.stop() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        title = { Text(stringResource(R.string.band_pick)) },
        text = {
            Column {
                Text(stringResource(R.string.band_pick_hint))
                bands.toSortedMap().forEach { (address, bpm) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onPicked(address) }.padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(bandName(address))
                        Text(bpm?.toString() ?: "--")
                    }
                }
            }
        },
    )
}

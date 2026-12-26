package net.gionn.runnercompanion

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

private val LIMITS = 100..200
private const val LIMIT_STEP = 5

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
    var limit by remember { mutableIntStateOf(settings.heartRateLimit) }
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
        val granted = context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
        if (granted == PackageManager.PERMISSION_GRANTED) picking = true
        else scanPermission.launch(Manifest.permission.BLUETOOTH_SCAN)
    }

    if (picking) {
        BandPicker(onPicked = ::chooseBand, onDismiss = { picking = false })
    }

    fun changeLimit(value: Int) {
        limit = value
        settings.heartRateLimit = value
    }

    DialScreen(
        number = heartRate?.toString() ?: "--",
        caption = stringResource(R.string.limit, limit),
        decrease = Step("−$LIMIT_STEP", stringResource(R.string.limit_decrease), limit > LIMITS.first) {
            changeLimit(limit - LIMIT_STEP)
        },
        increase = Step("+$LIMIT_STEP", stringResource(R.string.limit_increase), limit < LIMITS.last) {
            changeLimit(limit + LIMIT_STEP)
        },
        run = run.copy(onStart = { if (band == null) pickBand(thenStart = true) else run.onStart() }),
        modifier = modifier,
        numberColor = if (heartRate != null && heartRate > limit) MaterialTheme.colorScheme.error else Color.Unspecified,
    ) {
        val address = band
        if (address == null) {
            FilledTonalButton(onClick = { pickBand() }) { Text(stringResource(R.string.heart_rate_set_up)) }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(bandName(address), Modifier.weight(1f))
                TextButton(onClick = { pickBand() }) { Text(stringResource(R.string.band_change)) }
                TextButton(onClick = { chooseBand(null) }) { Text(stringResource(R.string.band_forget)) }
            }
        }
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

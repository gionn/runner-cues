package net.gionn.runnercues

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MetronomeScreen(
    settings: Settings,
    run: RunControl,
    modifier: Modifier = Modifier,
) {
    var bpm by remember { mutableIntStateOf(settings.bpm) }
    var volume by remember { mutableFloatStateOf(settings.volume) }

    fun changeBpm(value: Int) {
        bpm = value
        settings.bpm = value
    }

    DialScreen(
        number = bpm.toString(),
        caption = stringResource(R.string.bpm_unit),
        run = run,
        modifier = modifier,
        mainControl = {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                val size = Modifier.size(width = 128.dp, height = 88.dp)
                StepButton("−${Bpm.STEP}", stringResource(R.string.bpm_decrease), bpm > Bpm.MIN, 32.sp, size) {
                    changeBpm(Bpm.decrease(bpm))
                }
                StepButton("+${Bpm.STEP}", stringResource(R.string.bpm_increase), bpm < Bpm.MAX, 32.sp, size) {
                    changeBpm(Bpm.increase(bpm))
                }
            }
        },
    ) {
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
        SettingsButton { AutostartSwitch(run) }
    }
}

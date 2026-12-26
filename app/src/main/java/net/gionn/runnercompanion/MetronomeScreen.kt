package net.gionn.runnercompanion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
        decrease = Step("−${Bpm.STEP}", stringResource(R.string.bpm_decrease), bpm > Bpm.MIN) {
            changeBpm(Bpm.decrease(bpm))
        },
        increase = Step("+${Bpm.STEP}", stringResource(R.string.bpm_increase), bpm < Bpm.MAX) {
            changeBpm(Bpm.increase(bpm))
        },
        run = run,
        modifier = modifier,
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
    }
}

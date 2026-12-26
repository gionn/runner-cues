package net.gionn.runnercompanion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class Step(val text: String, val description: String, val enabled: Boolean, val onClick: () -> Unit)

data class RunControl(
    val running: Boolean,
    val onStart: () -> Unit,
    val onStop: () -> Unit,
    val autostart: Boolean,
    val onAutostartChange: (Boolean) -> Unit,
)

/** The layout shared by both tabs: a large number, two step buttons, Start/Stop, the tab's own options, then autostart. */
@Composable
fun DialScreen(
    number: String,
    caption: String,
    decrease: Step,
    increase: Step,
    run: RunControl,
    modifier: Modifier = Modifier,
    numberColor: Color = Color.Unspecified,
    options: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(number, color = numberColor, fontSize = 120.sp, lineHeight = 120.sp)
            Text(caption, style = MaterialTheme.typography.titleLarge)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            StepButton(decrease)
            StepButton(increase)
        }
        Button(
            onClick = if (run.running) run.onStop else run.onStart,
            modifier = Modifier.fillMaxWidth().height(112.dp),
        ) {
            Text(stringResource(if (run.running) R.string.stop else R.string.start), fontSize = 36.sp)
        }
        options()
        AutostartSwitch(run.autostart, run.onAutostartChange)
    }
}

@Composable
private fun AutostartSwitch(enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = enabled, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.autostart), Modifier.weight(1f))
        Switch(checked = enabled, onCheckedChange = null)
    }
}

@Composable
private fun StepButton(step: Step) {
    FilledTonalButton(
        onClick = step.onClick,
        enabled = step.enabled,
        modifier = Modifier.size(width = 128.dp, height = 88.dp).semantics { contentDescription = step.description },
    ) {
        Text(step.text, fontSize = 32.sp)
    }
}

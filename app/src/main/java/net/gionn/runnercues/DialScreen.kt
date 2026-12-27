package net.gionn.runnercues

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class RunControl(
    val running: Boolean,
    val onStart: () -> Unit,
    val onStop: () -> Unit,
    val autostart: Boolean,
    val onAutostartChange: (Boolean) -> Unit,
)

/** The layout shared by both tabs: a large number, an optional main control, Start/Stop, then the tab's own options. */
@Composable
fun DialScreen(
    number: String,
    caption: String,
    run: RunControl,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    @DrawableRes backdrop: Int? = null,
    mainControl: @Composable ColumnScope.() -> Unit = {},
    options: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                if (backdrop != null) {
                    val tint = color.takeOrElse { MaterialTheme.colorScheme.primary }.copy(alpha = 0.2f)
                    // Overflows, because taking up space would push controls off small screens.
                    Icon(
                        painterResource(backdrop),
                        contentDescription = null,
                        Modifier.matchParentSize().offset(y = 14.dp).requiredSize(272.dp),
                        tint,
                    )
                }
                Text(number, color = color, fontSize = 120.sp, lineHeight = 120.sp)
            }
            Text(caption, color = color, style = MaterialTheme.typography.titleLarge)
        }
        mainControl()
        Button(
            onClick = if (run.running) run.onStop else run.onStart,
            modifier = Modifier.fillMaxWidth().height(112.dp),
        ) {
            Text(stringResource(if (run.running) R.string.stop else R.string.start), fontSize = 36.sp)
        }
        options()
    }
}

/** Opens a sheet with the tab's less used options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsButton(content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(stringResource(R.string.settings)) }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content { open = false }
            }
        }
    }
}

@Composable
fun AutostartSwitch(run: RunControl) =
    SwitchRow(stringResource(R.string.autostart), run.autostart, run.onAutostartChange)

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun StepButton(
    text: String,
    description: String,
    enabled: Boolean,
    fontSize: TextUnit,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.semantics { contentDescription = description },
    ) {
        Text(text, fontSize = fontSize)
    }
}

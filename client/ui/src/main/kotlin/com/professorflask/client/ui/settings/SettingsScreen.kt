package com.professorflask.client.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.professorflask.client.data.Settings
import com.professorflask.client.data.SettingsRepository
import com.professorflask.client.ui.R
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    val state: StateFlow<Settings> = repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    /** Clamped to the allowed range by the repository. */
    fun setSensitivity(dp: Int) {
        viewModelScope.launch { repository.setSensitivityDp(dp) }
    }

    fun setSplitRotate(enabled: Boolean) {
        viewModelScope.launch { repository.setSplitRotate(enabled) }
    }

    fun setColorblindShapes(enabled: Boolean) {
        viewModelScope.launch { repository.setColorblindShapes(enabled) }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        onSensitivity = viewModel::setSensitivity,
        onSplitRotate = viewModel::setSplitRotate,
        onShapes = viewModel::setColorblindShapes,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun SettingsContent(
    state: Settings,
    onSensitivity: (Int) -> Unit,
    onSplitRotate: (Boolean) -> Unit,
    onShapes: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.settings_sensitivity, state.sensitivityDp))
            Slider(
                value = state.sensitivityDp.toFloat(),
                onValueChange = { onSensitivity(it.toInt()) },
                valueRange = Settings.MIN_SENSITIVITY_DP.toFloat()..Settings.MAX_SENSITIVITY_DP.toFloat(),
                modifier = Modifier.testTag("settings_sensitivity"),
            )
            SwitchRow(R.string.settings_split_rotate, state.splitRotate, onSplitRotate, "settings_split_rotate")
            SwitchRow(R.string.settings_shapes, state.colorblindShapes, onShapes, "settings_shapes")
            OutlinedButton(onClick = onBack, Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_back)) }
        }
    }
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit, tag: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun SettingsPreview() = SettingsContent(Settings(sensitivityDp = 30, splitRotate = true), {}, {}, {}, {})

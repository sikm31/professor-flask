package com.professorflask.client.ui.freeplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.professorflask.client.ui.R
import com.professorflask.engine.LevelTable
import com.professorflask.engine.Speed
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class FreePlayUiState(val level: Int = LevelTable.MIN_LEVEL, val speed: Speed = Speed.LOW)

/** Level and speed choice of the free play mode (available after the campaign is completed). */
@HiltViewModel
class FreePlayViewModel @Inject constructor() : ViewModel() {
    private val _state = MutableStateFlow(FreePlayUiState())
    val state: StateFlow<FreePlayUiState> = _state.asStateFlow()

    fun selectLevel(level: Int) =
        _state.update { it.copy(level = level.coerceIn(LevelTable.MIN_LEVEL, LevelTable.MAX_LEVEL)) }

    fun selectSpeed(speed: Speed) = _state.update { it.copy(speed = speed) }
}

@Composable
fun FreePlayScreen(
    onStart: (level: Int, speed: Speed) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FreePlayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FreePlayContent(
        state = state,
        onLevel = viewModel::selectLevel,
        onSpeed = viewModel::selectSpeed,
        onStart = { onStart(state.level, state.speed) },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun FreePlayContent(
    state: FreePlayUiState,
    onLevel: (Int) -> Unit,
    onSpeed: (Speed) -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.free_play_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.free_play_level, state.level))
            Slider(
                value = state.level.toFloat(),
                onValueChange = { onLevel(it.toInt()) },
                valueRange = LevelTable.MIN_LEVEL.toFloat()..LevelTable.MAX_LEVEL.toFloat(),
                steps = LevelTable.MAX_LEVEL - LevelTable.MIN_LEVEL - 1,
                modifier = Modifier.testTag("free_level_slider"),
            )
            Text(stringResource(R.string.free_play_speed))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (speed in Speed.entries) {
                    FilterChip(
                        selected = state.speed == speed,
                        onClick = { onSpeed(speed) },
                        label = { Text(stringResource(speed.label())) },
                        modifier = Modifier.testTag("speed_${speed.name}"),
                    )
                }
            }
            Button(onClick = onStart, Modifier.fillMaxWidth().testTag("free_start")) {
                Text(stringResource(R.string.free_play_start))
            }
            OutlinedButton(onClick = onBack, Modifier.fillMaxWidth()) { Text(stringResource(R.string.common_back)) }
        }
    }
}

internal fun Speed.label(): Int = when (this) {
    Speed.LOW -> R.string.speed_low
    Speed.MED -> R.string.speed_med
    Speed.HI -> R.string.speed_hi
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun FreePlayPreview() = FreePlayContent(FreePlayUiState(level = 12, speed = Speed.MED), {}, {}, {}, {})

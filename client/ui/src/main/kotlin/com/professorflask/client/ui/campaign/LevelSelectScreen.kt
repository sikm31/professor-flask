package com.professorflask.client.ui.campaign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.professorflask.client.data.CampaignProgress
import com.professorflask.client.data.ProgressRepository
import com.professorflask.client.ui.R
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class LevelSelectUiState(val maxUnlockedLevel: Int = 0) {
    val levels: List<Int> get() = (0..CampaignProgress.MAX_LEVEL).toList()

    /** Levels open strictly in sequence: 0..[maxUnlockedLevel]. */
    fun isUnlocked(level: Int): Boolean = level in 0..maxUnlockedLevel
}

@HiltViewModel
class LevelSelectViewModel @Inject constructor(progress: ProgressRepository) : ViewModel() {
    val state: StateFlow<LevelSelectUiState> = progress.progress
        .map { LevelSelectUiState(it.maxUnlockedLevel) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LevelSelectUiState())
}

@Composable
fun LevelSelectScreen(
    onLevel: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LevelSelectViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LevelSelectContent(state, onLevel, onBack, modifier)
}

@Composable
fun LevelSelectContent(
    state: LevelSelectUiState,
    onLevel: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.campaign_title), style = MaterialTheme.typography.headlineMedium)
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(state.levels) { level ->
                    val unlocked = state.isUnlocked(level)
                    val description = stringResource(
                        if (unlocked) R.string.campaign_level_open else R.string.campaign_level_locked,
                        level,
                    )
                    Button(
                        onClick = { onLevel(level) },
                        enabled = unlocked,
                        modifier = Modifier.testTag("level_$level").semantics { contentDescription = description },
                    ) { Text(level.toString()) }
                }
            }
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun LevelSelectPreview() = LevelSelectContent(LevelSelectUiState(maxUnlockedLevel = 5), {}, {})

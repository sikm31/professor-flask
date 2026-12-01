package com.professorflask.client.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.professorflask.client.data.ProgressRepository
import com.professorflask.client.ui.R
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class MenuUiState(val freePlayAvailable: Boolean = false)

/** Free play appears once the campaign is completed (level 20 passed). */
@HiltViewModel
class MenuViewModel @Inject constructor(progress: ProgressRepository) : ViewModel() {
    val state: StateFlow<MenuUiState> = progress.progress
        .map { MenuUiState(freePlayAvailable = it.campaignCompleted) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MenuUiState())
}

@Composable
fun MenuScreen(
    onCampaign: () -> Unit,
    onFreePlay: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MenuViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MenuContent(state, onCampaign, onFreePlay, onSettings, modifier)
}

@Composable
fun MenuContent(
    state: MenuUiState,
    onCampaign: () -> Unit,
    onFreePlay: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(stringResource(R.string.menu_title), style = MaterialTheme.typography.displaySmall)
            Button(onClick = onCampaign, Modifier.fillMaxWidth().testTag("menu_campaign")) {
                Text(stringResource(R.string.menu_campaign))
            }
            if (state.freePlayAvailable) {
                Button(onClick = onFreePlay, Modifier.fillMaxWidth().testTag("menu_free_play")) {
                    Text(stringResource(R.string.menu_free_play))
                }
            }
            OutlinedButton(onClick = onSettings, Modifier.fillMaxWidth().testTag("menu_settings")) {
                Text(stringResource(R.string.menu_settings))
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun MenuPreview() = MenuContent(MenuUiState(freePlayAvailable = true), {}, {}, {})

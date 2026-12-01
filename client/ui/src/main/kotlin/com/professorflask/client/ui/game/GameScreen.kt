package com.professorflask.client.ui.game

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.professorflask.client.input.GamepadMapper
import com.professorflask.client.render.AnimationState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.professorflask.client.input.InputCommand
import com.professorflask.client.input.gestureInput
import com.professorflask.client.render.BoardCanvas
import com.professorflask.client.render.NextCapsuleCanvas
import com.professorflask.client.render.RenderBoard
import com.professorflask.client.render.RenderNext
import com.professorflask.client.render.PillColor
import com.professorflask.client.ui.R
import com.professorflask.engine.EngineConfig
import com.professorflask.engine.MatchStats
import com.professorflask.engine.Speed

/** Stateful entry point: starts the game once and runs the frame loop. */
@Composable
fun GameScreen(
    level: Int,
    speed: Speed,
    campaign: Boolean,
    onExit: () -> Unit,
    onNextLevel: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var fraction by remember { mutableFloatStateOf(0f) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(level, speed, campaign) { viewModel.start(level, speed, campaign) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.pause() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(state.status == GameStatus.RUNNING) {
        if (state.status == GameStatus.RUNNING) {
            while (true) {
                withFrameNanos { viewModel.onFrame(it) }
                fraction = viewModel.fraction
            }
        } else {
            fraction = 0f
        }
    }

    GameContent(
        state = state,
        onPress = viewModel::onButtonPress,
        onRelease = viewModel::onButtonRelease,
        onPause = viewModel::pause,
        onResume = viewModel::resume,
        onRestart = viewModel::restart,
        onExit = onExit,
        onNextLevel = { onNextLevel(state.level + 1) },
        modifier = modifier
            .focusRequester(focusRequester)
            .onFocusChanged { if (!it.isFocused) viewModel.releaseButtons() }
            .focusable()
            .onPreviewKeyEvent { event -> handleKey(event, viewModel) },
        gestureModifier = Modifier.gestureInput(viewModel.recognizer, viewModel::onCommand),
        animation = viewModel.animation,
        fraction = fraction,
    )
}

private fun handleKey(event: KeyEvent, viewModel: GameViewModel): Boolean {
    val command = GamepadMapper.map(event.nativeKeyEvent.keyCode) ?: return false
    when (event.type) {
        KeyEventType.KeyDown -> if (event.nativeKeyEvent.repeatCount == 0) viewModel.onButtonPress(command)
        KeyEventType.KeyUp -> viewModel.onButtonRelease(command)
    }
    return true
}

/** Stateless screen content (previewable). */
@Composable
fun GameContent(
    state: GameUiState,
    onPress: (InputCommand) -> Unit,
    onRelease: (InputCommand) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit,
    onNextLevel: () -> Unit,
    modifier: Modifier = Modifier,
    gestureModifier: Modifier = Modifier,
    animation: AnimationState? = null,
    fraction: Float = 0f,
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.game_level, state.level))
                    Text(stringResource(R.string.game_viruses_left, state.virusesLeft))
                    OutlinedButton(onClick = onPause) { Text(stringResource(R.string.game_pause)) }
                }
                Row(Modifier.weight(1f).fillMaxWidth().then(gestureModifier), verticalAlignment = Alignment.Top) {
                    BoardCanvas(
                        state.board, Modifier.weight(1f),
                        animation = animation, tick = state.tick, fraction = fraction, showShapes = state.showShapes,
                    )
                    state.board.next?.let {
                        NextCapsuleCanvas(it, Modifier.width(72.dp).padding(start = 8.dp), showShapes = state.showShapes)
                    }
                }
                ControlButtons(onPress, onRelease)
            }
            when (state.status) {
                GameStatus.PAUSED -> PauseOverlay(onResume, onExit)
                GameStatus.WON -> EndOverlay(
                    R.string.game_won, state.stats, onRestart, onExit,
                    onNextLevel = if (state.hasNextLevel) onNextLevel else null,
                )
                GameStatus.LOST -> EndOverlay(R.string.game_lost, state.stats, onRestart, onExit)
                else -> Unit
            }
        }
    }
}

@Composable
private fun ControlButtons(onPress: (InputCommand) -> Unit, onRelease: (InputCommand) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ControlButton(R.string.game_btn_left, InputCommand.LEFT, onPress, onRelease)
        ControlButton(R.string.game_btn_rotate, InputCommand.ROT_CW, onPress, onRelease)
        ControlButton(R.string.game_btn_right, InputCommand.RIGHT, onPress, onRelease)
        ControlButton(R.string.game_btn_soft, InputCommand.SOFT, onPress, onRelease)
        ControlButton(R.string.game_btn_hard, InputCommand.HARD, onPress, onRelease)
    }
}

/** Press-and-hold button: reports press and release so that the model can auto-repeat. */
@Composable
private fun RowScope.ControlButton(
    label: Int,
    command: InputCommand,
    onPress: (InputCommand) -> Unit,
    onRelease: (InputCommand) -> Unit,
) {
    val currentPress by rememberUpdatedState(onPress)
    val currentRelease by rememberUpdatedState(onRelease)
    Surface(
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("btn_${command.name}")
            .semantics { role = Role.Button }
            .pointerInput(command) {
                detectTapGestures(onPress = {
                    currentPress(command)
                    try {
                        tryAwaitRelease()
                    } finally {
                        currentRelease(command)
                    }
                })
            },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
            Text(stringResource(label), maxLines = 1)
        }
    }
}

@Composable
private fun PauseOverlay(onResume: () -> Unit, onExit: () -> Unit) {
    Overlay(title = stringResource(R.string.game_paused)) {
        Button(onClick = onResume) { Text(stringResource(R.string.game_resume)) }
        OutlinedButton(onClick = onExit) { Text(stringResource(R.string.game_exit)) }
    }
}

@Composable
private fun EndOverlay(
    title: Int,
    stats: MatchStats,
    onRestart: () -> Unit,
    onExit: () -> Unit,
    onNextLevel: (() -> Unit)? = null,
) {
    Overlay(title = stringResource(title)) {
        Text(stringResource(R.string.game_stat_time, stats.ticks / EngineConfig.TICKS_PER_SECOND))
        Text(stringResource(R.string.game_stat_capsules, stats.capsulesUsed))
        Text(stringResource(R.string.game_stat_viruses, stats.virusesCleared))
        if (onNextLevel != null) {
            Button(onClick = onNextLevel) { Text(stringResource(R.string.game_next_level)) }
            OutlinedButton(onClick = onRestart) { Text(stringResource(R.string.game_retry)) }
        } else {
            Button(onClick = onRestart) { Text(stringResource(R.string.game_retry)) }
        }
        OutlinedButton(onClick = onExit) { Text(stringResource(R.string.game_exit)) }
    }
}

@Composable
private fun Overlay(title: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.large,
            tonalElevation = 8.dp,
        ) {
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium)
                content()
            }
        }
    }
}

private fun previewState(status: GameStatus) = GameUiState(
    status = status,
    board = RenderBoard(
        RenderBoard.COLS, RenderBoard.ROWS, IntArray(RenderBoard.COLS * RenderBoard.ROWS),
        next = RenderNext(PillColor.RED, PillColor.BLUE),
    ),
    level = 3,
    virusesLeft = 16,
    stats = MatchStats(ticks = 3600, virusesCleared = 16, capsulesUsed = 22),
    campaign = true,
    hasNextLevel = true,
)

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun RunningPreview() = GameContent(previewState(GameStatus.RUNNING), {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun PausedPreview() = GameContent(previewState(GameStatus.PAUSED), {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun WonPreview() = GameContent(previewState(GameStatus.WON), {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun LostPreview() = GameContent(previewState(GameStatus.LOST), {}, {}, {}, {}, {}, {}, {})

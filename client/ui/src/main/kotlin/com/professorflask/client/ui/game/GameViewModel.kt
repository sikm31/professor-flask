package com.professorflask.client.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.professorflask.client.data.ProgressRepository
import com.professorflask.client.data.SettingsRepository
import com.professorflask.client.render.AnimationState
import com.professorflask.client.input.ButtonRepeater
import com.professorflask.engine.LevelTable
import com.professorflask.client.input.GestureRecognizer
import com.professorflask.client.input.InputCommand
import com.professorflask.client.render.RenderBoard
import com.professorflask.engine.Action
import com.professorflask.engine.Engine
import com.professorflask.engine.EngineConfig
import com.professorflask.engine.GameEvent
import com.professorflask.engine.GameResult
import com.professorflask.engine.MatchStats
import com.professorflask.engine.Replay
import com.professorflask.engine.Speed
import com.professorflask.engine.TickInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Creates engines; the real implementation wraps `Engine.create` (T16). */
fun interface EngineFactory {
    fun create(seed: Long, level: Int, speed: Speed): Engine
}

/** Source of match seeds (client side, so reading time/randomness here is fine). */
fun interface SeedSource {
    fun nextSeed(): Long
}

enum class GameStatus { IDLE, RUNNING, PAUSED, WON, LOST }

data class GameUiState(
    val status: GameStatus = GameStatus.IDLE,
    val board: RenderBoard = RenderBoard.empty(),
    val level: Int = 0,
    val virusesLeft: Int = 0,
    val stats: MatchStats = MatchStats(),
    /** Engine tick the [board] belongs to; the animation clock. */
    val tick: Int = 0,
    val campaign: Boolean = false,
    /** True if a win can continue with the next campaign level. */
    val hasNextLevel: Boolean = false,
    val showShapes: Boolean = false,
)

/**
 * Game loop and state of one single-player game. The Compose screen calls [onFrame] with the frame
 * clock time; the model converts it to a whole number of fixed 60 Hz engine ticks. All calls come
 * from the main thread. Time is read only on the client; the engine sees ticks and actions.
 */
@HiltViewModel
class GameViewModel @Inject constructor(
    private val engineFactory: EngineFactory,
    private val seedSource: SeedSource,
    private val progress: ProgressRepository,
    settings: SettingsRepository,
) : ViewModel() {

    /** Gesture recognizer owned by the model so that it can be told about spawns. */
    val recognizer: GestureRecognizer = GestureRecognizer()

    /** Auto-repeat for on-screen buttons and gamepad; gestures do not use it. Ticked once per engine tick. */
    private val repeater = ButtonRepeater()

    private var driver = AnimationDriver()

    /** Animation state of the current game (replaced on restart). */
    val animation: AnimationState get() = driver.animation

    private val adapter = BoardAdapter()
    private var showShapes = false
    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private var engine: Engine? = null
    private var level = 0
    private var speed = Speed.LOW
    private var campaign = false
    private var seed = 0L
    private val recorded = ArrayList<TickInput>()
    private val pending = ArrayList<Action>()

    // Time is accumulated in units of nanosecond * TICKS_PER_SECOND; one tick = 1e9 units. Exact, no drift.
    private var accumulator = 0L
    private var lastFrameNanos = NO_FRAME

    init {
        viewModelScope.launch {
            settings.settings.collect { s ->
                recognizer.config = recognizer.config.copy(columnDp = s.sensitivityDp.toFloat(), splitRotate = s.splitRotate)
                showShapes = s.colorblindShapes
                _state.update { it.copy(showShapes = s.colorblindShapes) }
            }
        }
    }

    /**
     * Starts a game once; calls while a game exists are ignored (screen recreation).
     * In a [campaign] game a win unlocks the next level.
     */
    fun start(level: Int, speed: Speed, campaign: Boolean = false) {
        if (engine != null) return
        this.campaign = campaign
        begin(level, speed)
    }

    /** Starts a fresh game (new seed) with the same level and speed. */
    fun restart() = begin(level, speed)

    /**
     * Fraction (0..1) of the current engine tick elapsed on the frame clock; render-only interpolation.
     * Zero unless the game is running.
     */
    val fraction: Float
        get() = if (_state.value.status == GameStatus.RUNNING) {
            accumulator.toFloat() / NANOS_PER_SECOND
        } else {
            0f
        }

    private fun begin(level: Int, speed: Speed) {
        this.level = level
        this.speed = speed
        seed = seedSource.nextSeed()
        val e = engineFactory.create(seed, level, speed)
        engine = e
        driver = AnimationDriver().also { it.reset(e.state) }
        repeater.releaseAll()
        recorded.clear()
        pending.clear()
        accumulator = 0L
        lastFrameNanos = NO_FRAME
        recognizer.onCancel()
        recognizer.onSpawn()
        publish(GameStatus.RUNNING)
    }

    fun onCommand(command: InputCommand) {
        if (_state.value.status != GameStatus.RUNNING) return
        pending += command.toAction()
    }

    /** A button or gamepad key went down; may repeat until [onButtonRelease]. */
    fun onButtonPress(command: InputCommand) {
        if (_state.value.status != GameStatus.RUNNING) return
        for (c in repeater.press(command)) pending += c.toAction()
    }

    fun onButtonRelease(command: InputCommand) = repeater.release(command)

    /** Focus loss or similar: no button counts as held any more. */
    fun releaseButtons() = repeater.releaseAll()

    /** Pauses; queued input is dropped and held buttons are released. */
    fun pause() {
        if (_state.value.status != GameStatus.RUNNING) return
        pending.clear()
        repeater.releaseAll()
        recognizer.onCancel()
        publish(GameStatus.PAUSED)
    }

    /** Resumes without catching up the time spent in pause. */
    fun resume() {
        if (_state.value.status != GameStatus.PAUSED) return
        accumulator = 0L
        lastFrameNanos = NO_FRAME
        publish(GameStatus.RUNNING)
    }

    /**
     * Frame clock callback. Runs as many ticks as the elapsed time requires (a single frame is
     * capped at [MAX_TICKS_PER_FRAME] ticks worth of time). The first frame after start/resume
     * only sets the time origin.
     */
    fun onFrame(frameTimeNanos: Long) {
        val e = engine ?: return
        if (_state.value.status != GameStatus.RUNNING) return
        if (lastFrameNanos == NO_FRAME) {
            lastFrameNanos = frameTimeNanos
            return
        }
        val delta = (frameTimeNanos - lastFrameNanos).coerceIn(0L, MAX_FRAME_DELTA_NANOS)
        lastFrameNanos = frameTimeNanos
        accumulator += delta * EngineConfig.TICKS_PER_SECOND
        var ticks = 0
        var status = GameStatus.RUNNING
        while (accumulator >= NANOS_PER_SECOND && status == GameStatus.RUNNING) {
            accumulator -= NANOS_PER_SECOND
            status = tick(e)
            ticks++
        }
        if (ticks > 0) {
            publish(status)
            if (status == GameStatus.WON && campaign) {
                viewModelScope.launch { progress.onLevelWon(level) }
            }
        }
    }

    private fun tick(e: Engine): GameStatus {
        val tick = e.state.tick
        for (c in repeater.tick()) pending += c.toAction()
        val inputs = if (pending.isEmpty()) emptyList() else pending.toList()
        for (a in inputs) recorded += TickInput(tick, a)
        pending.clear()
        var status = GameStatus.RUNNING
        val events = e.step(inputs)
        driver.onTick(e.state, events)
        for (event in events) {
            when (event) {
                GameEvent.CapsuleSpawned -> recognizer.onSpawn()
                GameEvent.Won -> status = GameStatus.WON
                GameEvent.Lost -> status = GameStatus.LOST
                else -> Unit
            }
        }
        if (status == GameStatus.RUNNING) {
            status = when (e.result) {
                GameResult.Won -> GameStatus.WON
                GameResult.Lost -> GameStatus.LOST
                GameResult.InProgress -> GameStatus.RUNNING
            }
        }
        return status
    }

    /** The match recorded so far; `endTick` is the current engine tick, so abandoned games are valid too. */
    fun buildReplay(): Replay {
        val e = checkNotNull(engine) { "game not started" }
        return Replay(
            engineVersion = EngineConfig.ENGINE_VERSION,
            seed = seed,
            level = level,
            speed = speed,
            inputs = recorded.toList(),
            endTick = e.state.tick,
        )
    }

    private fun publish(status: GameStatus) {
        val view = checkNotNull(engine).state
        _state.value = GameUiState(
            status = status,
            board = adapter.adapt(view),
            level = level,
            virusesLeft = view.virusesLeft,
            stats = view.stats,
            tick = view.tick,
            campaign = campaign,
            hasNextLevel = campaign && level < LevelTable.MAX_LEVEL,
            showShapes = showShapes,
        )
    }

    private companion object {
        const val NO_FRAME = Long.MIN_VALUE
        const val NANOS_PER_SECOND = 1_000_000_000L
        const val MAX_TICKS_PER_FRAME = 6
        const val MAX_FRAME_DELTA_NANOS = MAX_TICKS_PER_FRAME * NANOS_PER_SECOND / EngineConfig.TICKS_PER_SECOND
    }
}

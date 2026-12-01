package com.professorflask.benchmark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.professorflask.client.data.ProgressRepository
import com.professorflask.client.data.SettingsRepository
import com.professorflask.client.ui.game.EngineFactory
import com.professorflask.client.ui.game.GameScreen
import com.professorflask.client.ui.game.GameViewModel
import com.professorflask.client.ui.game.SeedSource
import com.professorflask.engine.Action
import com.professorflask.engine.Engine
import com.professorflask.engine.EngineConfig
import com.professorflask.engine.GameEvent
import com.professorflask.engine.Speed
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Macrobenchmark entry point (build type `benchmark` only). Opens the regular game screen and plays the
 * golden replay `win_level20` in real time (60 ticks/s) through the normal render path and animations.
 * Inputs come from the replay by engine tick instead of the touch controls.
 */
@AndroidEntryPoint
class BenchmarkReplayActivity : ComponentActivity() {
    @Inject lateinit var progress: ProgressRepository

    @Inject lateinit var settings: SettingsRepository

    private val replay: GoldenReplay by lazy {
        assets.open(ASSET).bufferedReader().use { GoldenReplay.parse(it.readText()) }
    }

    private val viewModel: GameViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val engines = EngineFactory { seed, level, speed ->
                    ReplayEngine(Engine.create(seed, level, speed), replay.inputs)
                }
                val seeds = SeedSource { replay.seed }
                return GameViewModel(engines, seeds, progress, settings) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                GameScreen(
                    level = replay.level,
                    speed = replay.speed,
                    campaign = false,
                    onExit = { finish() },
                    onNextLevel = {},
                    viewModel = viewModel,
                )
            }
        }
    }

    private companion object {
        const val ASSET = "win_level20.txt"
    }
}

/** Header and inputs of a golden replay file (no checksum line, so `ReplayFile.decode` does not apply). */
internal class GoldenReplay(
    val seed: Long,
    val level: Int,
    val speed: Speed,
    val inputs: Map<Int, List<Action>>,
) {
    companion object {
        /** Reads the `PFREPLAY` header fields and `<tick> <ACTION>` lines; stops at the first other line (`hash ...`). */
        fun parse(text: String): GoldenReplay {
            val lines = text.lines()
            require(lines.firstOrNull() == "PFREPLAY 1") { "Not a PFREPLAY 1 file" }
            var engine = -1
            var seed = 0L
            var level = -1
            var speed: Speed? = null
            val inputs = HashMap<Int, MutableList<Action>>()
            for (line in lines.drop(1)) {
                if (line.startsWith("#") || line.isEmpty()) continue
                val parts = line.split(' ')
                val tick = parts[0].toIntOrNull()
                if (tick != null) {
                    inputs.getOrPut(tick) { ArrayList() }.add(Action.valueOf(parts[1]))
                    continue
                }
                when (parts[0]) {
                    "engine" -> engine = parts[1].toInt()
                    "seed" -> seed = parts[1].toLong()
                    "level" -> level = parts[1].toInt()
                    "speed" -> speed = Speed.valueOf(parts[1])
                    "end" -> Unit
                    else -> break
                }
            }
            require(engine == EngineConfig.ENGINE_VERSION) { "Engine version $engine != ${EngineConfig.ENGINE_VERSION}" }
            return GoldenReplay(seed, level, checkNotNull(speed), inputs)
        }
    }
}

/** Engine that ignores the caller's inputs and feeds the recorded actions of each tick to [delegate]. */
internal class ReplayEngine(
    private val delegate: Engine,
    private val recorded: Map<Int, List<Action>>,
) : Engine by delegate {
    override fun step(inputs: List<Action>): List<GameEvent> =
        delegate.step(recorded[delegate.state.tick].orEmpty())
}

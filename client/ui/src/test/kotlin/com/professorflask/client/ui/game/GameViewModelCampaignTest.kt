@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.professorflask.client.ui.game

import com.professorflask.client.data.CampaignProgress
import com.professorflask.client.data.Settings
import com.professorflask.client.input.InputCommand
import com.professorflask.client.ui.FakeProgressRepository
import com.professorflask.client.ui.FakeSettingsRepository
import com.professorflask.engine.Action
import com.professorflask.engine.Engine
import com.professorflask.engine.GameEvent
import com.professorflask.engine.Speed
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

class GameViewModelCampaignTest {
    private val sec = 1_000_000_000L
    private fun f(n: Int) = (n * sec + 59) / 60

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(
        engine: FakeEngine,
        progress: FakeProgressRepository = FakeProgressRepository(),
        settings: FakeSettingsRepository = FakeSettingsRepository(),
        level: Int = 0,
        campaign: Boolean = true,
    ) = GameViewModel({ _, _, _ -> engine }, { 1L }, progress, settings).also { it.start(level, Speed.LOW, campaign) }

    private fun GameViewModel.run(frames: Int) {
        onFrame(0)
        for (i in 1..frames) onFrame(f(i))
    }

    @Test
    fun `campaign win unlocks the next level`() {
        val progress = FakeProgressRepository()
        val vm = vm(FakeEngine { if (it == 3) listOf(GameEvent.Won) else emptyList() }, progress)
        vm.run(10)
        assertEquals(GameStatus.WON, vm.state.value.status)
        assertEquals(listOf(0), progress.wonLevels)
        assertEquals(1, progress.current.maxUnlockedLevel)
        assertTrue(vm.state.value.hasNextLevel)
    }

    @Test
    fun `losing or a non campaign win does not touch progress`() {
        val progress = FakeProgressRepository()
        vm(FakeEngine { if (it == 3) listOf(GameEvent.Lost) else emptyList() }, progress).run(10)
        vm(FakeEngine { if (it == 3) listOf(GameEvent.Won) else emptyList() }, progress, campaign = false).run(10)
        assertEquals(emptyList(), progress.wonLevels)
    }

    @Test
    fun `win is reported once and the last level has no next level`() {
        val progress = FakeProgressRepository(CampaignProgress(maxUnlockedLevel = 20))
        val vm = vm(FakeEngine { if (it == 3) listOf(GameEvent.Won) else emptyList() }, progress, level = 20)
        vm.run(30)
        assertEquals(listOf(20), progress.wonLevels)
        assertFalse(vm.state.value.hasNextLevel)
    }

    @Test
    fun `free play unlocks after level 20 is won`() {
        val progress = FakeProgressRepository(CampaignProgress(maxUnlockedLevel = 20))
        vm(FakeEngine { if (it == 3) listOf(GameEvent.Won) else emptyList() }, progress, level = 20).run(10)
        assertTrue(progress.current.campaignCompleted)
    }

    @Test
    fun `held button repeats with DAS and ARR once per tick and stops on release`() {
        val engine = FakeEngine()
        val vm = vm(engine)
        vm.onFrame(0)
        vm.onButtonPress(InputCommand.LEFT)
        for (i in 1..30) vm.onFrame(f(i))
        // Immediate fire, then DAS 10 ticks, then every 4 ticks: ticks 10, 14, 18, 22, 26, 30.
        val lefts = engine.stepInputs.count { it == Action.LEFT }
        assertEquals(1 + 6, lefts)
        vm.onButtonRelease(InputCommand.LEFT)
        for (i in 31..60) vm.onFrame(f(i))
        assertEquals(lefts, engine.stepInputs.count { it == Action.LEFT })
    }

    @Test
    fun `pause releases held buttons`() {
        val engine = FakeEngine()
        val vm = vm(engine)
        vm.onFrame(0)
        vm.onButtonPress(InputCommand.RIGHT)
        vm.onFrame(f(1))
        vm.pause()
        vm.resume()
        vm.onFrame(0)
        for (i in 1..40) vm.onFrame(f(i))
        assertEquals(1, engine.stepInputs.count { it == Action.RIGHT })
    }

    @Test
    fun `rotate and hard buttons do not repeat`() {
        val engine = FakeEngine()
        val vm = vm(engine)
        vm.onFrame(0)
        vm.onButtonPress(InputCommand.ROT_CW)
        vm.onButtonPress(InputCommand.HARD)
        for (i in 1..40) vm.onFrame(f(i))
        assertEquals(listOf(Action.ROT_CW, Action.HARD), engine.stepInputs.toList())
    }

    @Test
    fun `settings reach the gesture recognizer and the render flag`() {
        val settings = FakeSettingsRepository(Settings(sensitivityDp = 32, splitRotate = true, colorblindShapes = true))
        val vm = vm(FakeEngine(), settings = settings)
        assertEquals(32f, vm.recognizer.config.columnDp)
        assertTrue(vm.recognizer.config.splitRotate)
        assertTrue(vm.state.value.showShapes)
        kotlinx.coroutines.runBlocking { settings.setSensitivityDp(100) }
        assertEquals(40f, vm.recognizer.config.columnDp)
    }

    @Test
    fun `real engine starts on level 0 and runs a second of ticks`() {
        val vm = GameViewModel({ seed, level, speed -> Engine.create(seed, level, speed) }, { 7L },
            FakeProgressRepository(), FakeSettingsRepository())
        vm.start(0, Speed.LOW, campaign = true)
        assertEquals(4, vm.state.value.virusesLeft)
        vm.run(60)
        assertEquals(60, vm.state.value.stats.ticks)
        assertEquals(GameStatus.RUNNING, vm.state.value.status)
        assertTrue(vm.state.value.board.active != null)
    }
}

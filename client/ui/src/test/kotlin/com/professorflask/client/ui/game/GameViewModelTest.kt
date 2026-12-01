@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.professorflask.client.ui.game

import com.professorflask.client.input.InputCommand
import com.professorflask.client.render.RenderCell
import com.professorflask.engine.Action
import com.professorflask.engine.Board
import com.professorflask.engine.CapsuleColor
import com.professorflask.engine.CapsulePair
import com.professorflask.engine.Cell
import com.professorflask.engine.Engine
import com.professorflask.engine.GameEvent
import com.professorflask.engine.GameResult
import com.professorflask.engine.GameView
import com.professorflask.engine.Link
import com.professorflask.engine.MatchStats
import com.professorflask.engine.Phase
import com.professorflask.engine.Speed
import com.professorflask.engine.TickInput
import com.professorflask.client.ui.FakeProgressRepository
import com.professorflask.client.ui.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FakeEngine(
    private val events: (tick: Int) -> List<GameEvent> = { emptyList() },
) : Engine {
    val stepInputs = ArrayList<Action>()
    var board: Board = Board.EMPTY
    private var tick = 0
    private var res: GameResult = GameResult.InProgress

    override val state: GameView
        get() = GameView(
            tick = tick, board = board, clearing = emptyList(), capsule = null,
            next = CapsulePair(CapsuleColor.RED, CapsuleColor.BLUE), phase = Phase.CONTROL,
            phaseTicksLeft = 0, chain = 0, virusesLeft = board.virusCount(), gravityInterval = 25,
            result = res, stats = MatchStats(ticks = tick),
        )
    override val result: GameResult get() = res

    override fun step(inputs: List<Action>): List<GameEvent> {
        stepInputs.addAll(inputs)
        val ev = events(tick)
        tick++
        if (GameEvent.Won in ev) res = GameResult.Won
        if (GameEvent.Lost in ev) res = GameResult.Lost
        return ev
    }

    override fun stateHash(): Long = 0L
}

class GameViewModelTest {
    private val engine = FakeEngine { if (it == 9) listOf(GameEvent.CapsuleSpawned) else emptyList() }
    private var seeds = 100L
    private val progress = FakeProgressRepository()
    private val settings = FakeSettingsRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(e: FakeEngine = engine, campaign: Boolean = false) =
        GameViewModel({ _, _, _ -> e }, { seeds++ }, progress, settings).also { it.start(3, Speed.MED, campaign) }

    private fun GameViewModel.ticks() = state.value.stats.ticks

    // Frame times in ns.
    private val sec = 1_000_000_000L

    /** Time of 60 Hz frame number n, rounded up so that frame n has accumulated at least n ticks. */
    private fun f(n: Int) = (n * sec + 59) / 60

    @Test
    fun `one second of 60 Hz frames gives exactly 60 ticks`() {
        val vm = vm()
        for (i in 0..60) vm.onFrame(f(i))
        assertEquals(60, vm.ticks())
    }

    @Test
    fun `120 Hz and uneven frames give no drift over ten seconds`() {
        val vm = vm()
        // 10 seconds at 120 Hz, then 10 more with alternating 10 ms / 6.667 ms frames summing to exactly 1/60 s per 2 frames... use exact grid.
        for (i in 0..1200) vm.onFrame(i * sec / 120)
        assertEquals(600, vm.ticks())
        // irregular: 3 frames per 1/20 s (3 ticks) -> grid every 50 ms
        val vm2 = vm(FakeEngine())
        var t = 0L
        repeat(200) { vm2.onFrame(t); t += 20_000_000L }
        // 199 intervals of 20 ms = 3.98 s -> 238.8 -> 238 ticks
        assertEquals(238, vm2.ticks())
    }

    @Test
    fun `slow frame runs several ticks but a huge gap is capped`() {
        val vm = vm()
        vm.onFrame(0)
        vm.onFrame(50_000_000L) // 50 ms = 3 ticks
        assertEquals(3, vm.ticks())
        vm.onFrame(50_000_000L + 10 * sec) // 10 s stall
        assertEquals(3 + 6, vm.ticks())
    }

    @Test
    fun `no catch up after pause`() {
        val vm = vm()
        vm.onFrame(0)
        vm.onFrame(f(5))
        vm.onFrame(f(10))
        assertEquals(10, vm.ticks())
        vm.pause()
        assertEquals(GameStatus.PAUSED, vm.state.value.status)
        vm.onFrame(5 * sec) // ignored while paused
        assertEquals(10, vm.ticks())
        vm.resume()
        vm.onFrame(60 * sec) // first frame after resume is only the time origin
        assertEquals(10, vm.ticks())
        vm.onFrame(60 * sec + f(1))
        assertEquals(11, vm.ticks())
    }

    @Test
    fun `commands are mapped, recorded with tick and drained once`() {
        val vm = vm()
        vm.onFrame(0)
        vm.onFrame(f(1)) // tick 0
        vm.onCommand(InputCommand.LEFT)
        vm.onCommand(InputCommand.HARD)
        vm.onFrame(f(2)) // tick 1
        vm.onFrame(f(3)) // tick 2, no input
        assertEquals(listOf(Action.LEFT, Action.HARD), engine.stepInputs.toList())
        val replay = vm.buildReplay()
        assertEquals(listOf(TickInput(1, Action.LEFT), TickInput(1, Action.HARD)), replay.inputs)
        assertEquals(3, replay.endTick)
        assertEquals(100L, replay.seed)
        assertEquals(3, replay.level)
        assertEquals(Speed.MED, replay.speed)
    }

    @Test
    fun `commands while paused are dropped`() {
        val vm = vm()
        vm.onFrame(0)
        vm.onCommand(InputCommand.LEFT)
        vm.pause()
        vm.onCommand(InputCommand.RIGHT)
        vm.resume()
        vm.onFrame(0)
        vm.onFrame(f(1))
        assertEquals(emptyList<Action>(), engine.stepInputs.toList())
    }

    @Test
    fun `spawn event unblocks recognizer after hard drop`() {
        val vm = vm()
        vm.recognizer.onDown(0f, 0f, 0, 100f)
        vm.recognizer.onMove(0f, 60f, 10) // flick down: HARD, blocked
        assertTrue(vm.recognizer.isBlocked)
        vm.onFrame(0)
        for (i in 1..9) vm.onFrame(f(i))
        assertTrue(vm.recognizer.isBlocked) // tick 8 done, spawn is at tick 9
        vm.onFrame(f(10))
        assertTrue(!vm.recognizer.isBlocked)
    }

    @Test
    fun `win stops the loop and replay ends at the winning tick`() {
        val e = FakeEngine { if (it == 4) listOf(GameEvent.Won) else emptyList() }
        val vm = vm(e)
        for (i in 0..20) vm.onFrame(f(i))
        assertEquals(GameStatus.WON, vm.state.value.status)
        assertEquals(5, vm.ticks())
        assertEquals(5, vm.buildReplay().endTick)
    }

    @Test
    fun `loss status and restart with a new seed`() {
        val e = FakeEngine { if (it == 1) listOf(GameEvent.Lost) else emptyList() }
        val vm = vm(e)
        for (i in 0..5) vm.onFrame(f(i))
        assertEquals(GameStatus.LOST, vm.state.value.status)
        vm.restart()
        assertEquals(GameStatus.RUNNING, vm.state.value.status)
        assertEquals(101L, vm.buildReplay().seed)
    }

    @Test
    fun `start is idempotent`() {
        val vm = vm()
        vm.start(7, Speed.HI)
        assertEquals(3, vm.state.value.level)
    }

    @Test
    fun `board buffers alternate and never mutate the board in use`() {
        val e = FakeEngine()
        e.board = Board.EMPTY.with(15, 0, Cell.Virus(CapsuleColor.RED))
        val vm = vm(e)
        val first = vm.state.value.board
        vm.onFrame(0)
        vm.onFrame(f(1))
        val second = vm.state.value.board
        vm.onFrame(f(2))
        val third = vm.state.value.board
        assertNotSame(first.cells, second.cells)
        assertSame(first.cells, third.cells)
        assertEquals(RenderCell.virus(com.professorflask.client.render.PillColor.RED), second.cell(15, 0))
    }

    @Test
    fun `adapter maps halves with links`() {
        val e = FakeEngine()
        e.board = Board.EMPTY
            .with(14, 2, Cell.Half(CapsuleColor.YELLOW, Link.RIGHT))
            .with(14, 3, Cell.Half(CapsuleColor.BLUE, Link.LEFT))
        val b = BoardAdapter().adapt(e.state)
        val left = b.cell(14, 2)
        assertEquals(RenderCell.KIND_HALF, RenderCell.kind(left))
        assertEquals(com.professorflask.client.render.Link.RIGHT, RenderCell.link(left))
        assertEquals(CapsuleColor.BLUE.ordinal, RenderCell.colorIndex(b.cell(14, 3)))
        assertTrue(RenderCell.isEmpty(b.cell(0, 0)))
    }
}

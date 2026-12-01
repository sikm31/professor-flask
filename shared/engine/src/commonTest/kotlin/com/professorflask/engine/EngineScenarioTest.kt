package com.professorflask.engine

import com.professorflask.rng.MatchRng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Scenario tests on prepared boards. Tick numbers in comments count `step()` calls from the prepared state. */
class EngineScenarioTest {
    private val red = CapsuleColor.RED
    private val yellow = CapsuleColor.YELLOW
    private val blue = CapsuleColor.BLUE

    private fun virus(color: CapsuleColor) = Cell.Virus(color)

    private fun boardOf(vararg cells: Triple<Int, Int, Cell>): Board {
        var b = Board.EMPTY
        for ((r, c, cell) in cells) b = b.with(r, c, cell)
        return b
    }

    private fun v(row: Int, col: Int, color: CapsuleColor) = Triple(row, col, virus(color) as Cell)

    private fun h(row: Int, col: Int, color: CapsuleColor, link: Link = Link.NONE) =
        Triple(row, col, Cell.Half(color, link) as Cell)

    private fun base(): EngineState = CapsuleLogic.initial(Board.EMPTY, MatchRng(1L), Speed.MED).state

    /** Engine in CONTROL with a capsule at (row, col) in the given orientation. */
    private fun control(
        board: Board,
        a: CapsuleColor,
        b: CapsuleColor,
        row: Int = 0,
        col: Int = 3,
        rotation: Rotation = Rotation.HORIZONTAL_AB,
    ): EngineImpl {
        val s = base()
        val cap = s.capsule!!.copy(row = row, col = col, rotation = rotation, colors = CapsulePair(a, b))
        return EngineImpl.fromState(s.copy(board = board, capsule = cap), Speed.MED)
    }

    private fun inPhase(board: Board, phase: Phase, timer: Int): EngineImpl =
        EngineImpl.fromState(
            base().copy(board = board, capsule = null, phase = phase, phaseTimer = timer),
            Speed.MED,
        )

    private fun Engine.run(n: Int): List<GameEvent> {
        val all = ArrayList<GameEvent>()
        repeat(n) { all.addAll(step()) }
        return all
    }

    private fun cells(vararg rc: Pair<Int, Int>) = rc.map { Position(it.first, it.second) }

    @Test
    fun createPlacesVirusesAndSpawnsFirstCapsule() {
        val e = Engine.create(7L, 0, Speed.LOW)
        assertEquals(4, e.state.virusesLeft)
        assertEquals(Phase.CONTROL, e.state.phase)
        assertEquals(0, e.state.tick)
        assertEquals(1, e.state.stats.capsulesUsed)
        assertEquals(GameResult.InProgress, e.result)
        assertEquals(84, Engine.create(7L, 20, Speed.HI).state.virusesLeft)
    }

    @Test
    fun stepAdvancesTickAndStatsTicks() {
        val e = Engine.create(7L, 3, Speed.MED)
        e.step()
        e.step(listOf(Action.LEFT))
        assertEquals(2, e.state.tick)
        assertEquals(2, e.state.stats.ticks)
    }

    @Test
    fun singleClearTimingsAndOrphanLink() {
        val board = boardOf(v(15, 0, red), v(15, 1, red), v(15, 2, red), v(5, 7, yellow))
        val e = control(board, red, blue)
        val ev1 = e.step(listOf(Action.HARD))
        assertEquals(
            listOf<GameEvent>(
                GameEvent.CapsuleLocked,
                GameEvent.Cleared(1, cells((15 to 0), (15 to 1), (15 to 2), (15 to 3)), 3),
            ),
            ev1,
        )
        var st = e.state
        assertEquals(1, st.tick)
        assertEquals(Phase.CLEARING, st.phase)
        assertEquals(20, st.phaseTicksLeft)
        assertEquals(1, st.chain)
        assertEquals(cells((15 to 0), (15 to 1), (15 to 2), (15 to 3)), st.clearing)
        assertNull(st.capsule)
        assertEquals(3, st.stats.virusesCleared)
        assertEquals(1, st.stats.maxChain)
        // Cells stay on the board for the whole clearing phase.
        for (k in 2..20) {
            assertEquals(emptyList(), e.step())
            st = e.state
            assertEquals(Phase.CLEARING, st.phase)
            assertEquals(21 - k, st.phaseTicksLeft)
            assertTrue(st.board[15, 3] is Cell.Half)
            assertEquals(virus(red), st.board[15, 0])
        }
        // Tick 21: removal; the blue half lost its partner.
        assertEquals(emptyList(), e.step())
        st = e.state
        assertEquals(Phase.SPAWN_DELAY, st.phase)
        assertEquals(10, st.phaseTicksLeft)
        assertEquals(Cell.Empty, st.board[15, 3])
        assertEquals(Cell.Empty, st.board[15, 0])
        assertEquals(Cell.Half(blue, Link.NONE), st.board[15, 4])
        assertEquals(emptyList(), st.clearing)
        assertEquals(0, st.chain)
        for (k in 22..30) {
            e.step()
            assertEquals(Phase.SPAWN_DELAY, e.state.phase)
            assertEquals(31 - k, e.state.phaseTicksLeft)
        }
        assertEquals(listOf(GameEvent.CapsuleSpawned), e.step())
        st = e.state
        assertEquals(31, st.tick)
        assertEquals(Phase.CONTROL, st.phase)
        assertEquals(2, st.stats.capsulesUsed)
        assertEquals(3, st.stats.virusesCleared)
    }

    @Test
    fun lShapedClear() {
        val board = boardOf(
            v(12, 0, red), v(13, 0, red), v(14, 0, red), v(15, 0, red), v(15, 1, red), v(15, 2, red),
            v(5, 7, yellow),
        )
        val e = control(board, red, red)
        val ev = e.step(listOf(Action.HARD))
        val expected = cells((12 to 0), (13 to 0), (14 to 0), (15 to 0), (15 to 1), (15 to 2), (15 to 3), (15 to 4))
        assertEquals(GameEvent.Cleared(1, expected, 6), ev[1])
        assertEquals(expected, e.state.clearing)
    }

    @Test
    fun crossClear() {
        val board = boardOf(
            v(15, 3, blue),
            v(14, 1, red), v(14, 2, red), v(14, 4, red), v(14, 5, red), v(12, 3, red), v(11, 3, red),
            v(5, 7, yellow),
        )
        val e = control(board, red, red, row = 14, col = 3, rotation = Rotation.VERTICAL_AB)
        val ev = e.step(listOf(Action.HARD))
        val expected = cells((11 to 3), (12 to 3), (13 to 3), (14 to 1), (14 to 2), (14 to 3), (14 to 4), (14 to 5))
        assertEquals(GameEvent.Cleared(1, expected, 6), ev[1])
    }

    @Test
    fun lineOfThreeDoesNotClear() {
        val board = boardOf(v(15, 0, red), v(15, 1, red), v(5, 7, yellow))
        val e = control(board, red, blue)
        val ev = e.step(listOf(Action.HARD))
        assertEquals(listOf(GameEvent.CapsuleLocked), ev)
        assertEquals(Phase.SPAWN_DELAY, e.state.phase)
        assertEquals(10, e.state.phaseTicksLeft)
        assertEquals(0, e.state.stats.maxChain)
    }

    private fun chainBoardTwo() = boardOf(
        v(15, 2, red), v(15, 3, red),
        v(15, 4, blue), v(15, 5, blue), v(15, 6, blue),
        h(14, 3, blue),
        v(5, 6, red),
    )

    @Test
    fun chainOfTwo() {
        val e = control(chainBoardTwo(), red, red, col = 0)
        val ev1 = e.step(listOf(Action.HARD))
        assertEquals(1, (ev1[1] as GameEvent.Cleared).chain)
        for (k in 2..20) e.step()
        assertEquals(emptyList(), e.step()) // tick 21: removal, the blue half is loose
        assertEquals(Phase.FALLING, e.state.phase)
        assertEquals(3, e.state.phaseTicksLeft)
        assertEquals(Cell.Half(blue, Link.NONE), e.state.board[14, 3])
        e.step()
        e.step()
        e.step() // tick 24
        assertEquals(0, e.state.phaseTicksLeft)
        assertEquals(Cell.Half(blue, Link.NONE), e.state.board[14, 3])
        val ev = e.step() // tick 25: one row down, new line, chain 2
        assertEquals(
            listOf(GameEvent.Cleared(2, cells((15 to 3), (15 to 4), (15 to 5), (15 to 6)), 3)),
            ev,
        )
        assertEquals(25, e.state.tick)
        assertEquals(Phase.CLEARING, e.state.phase)
        assertEquals(20, e.state.phaseTicksLeft)
        assertEquals(2, e.state.chain)
        assertEquals(2, e.state.stats.maxChain)
        assertEquals(5, e.state.stats.virusesCleared)
        e.run(20)
        assertEquals(45, e.state.tick)
        assertEquals(Phase.SPAWN_DELAY, e.state.phase)
        assertEquals(0, e.state.chain)
        assertEquals(1, e.state.virusesLeft)
        e.run(10)
        assertEquals(Phase.CONTROL, e.state.phase)
        assertEquals(55, e.state.tick)
    }

    @Test
    fun chainOfThree() {
        val board = boardOf(
            v(15, 0, red), v(14, 0, red),
            v(15, 1, blue), v(15, 2, blue), v(15, 3, blue),
            v(14, 1, yellow), v(14, 2, yellow), v(14, 3, yellow),
            h(11, 0, blue), h(10, 0, red), h(9, 0, yellow),
            v(5, 6, red),
        )
        val e = control(board, red, red, row = 13, col = 0, rotation = Rotation.VERTICAL_AB)
        val chains = ArrayList<Pair<Int, Int>>()
        repeat(100) {
            for (ev in e.step(if (it == 0) listOf(Action.HARD) else emptyList())) {
                if (ev is GameEvent.Cleared) chains.add(e.state.tick to ev.chain)
            }
        }
        assertEquals(listOf(1 to 1, 37 to 2, 61 to 3), chains)
        assertEquals(3, e.state.stats.maxChain)
        assertEquals(8, e.state.stats.virusesCleared)
        assertEquals(1, e.state.virusesLeft)
        assertEquals(Phase.CONTROL, e.state.phase)
        assertEquals(100, e.state.tick) // the next capsule spawned at tick 91
        assertEquals(2, e.state.stats.capsulesUsed)
    }

    @Test
    fun fallingSinglesAndPairsOneRowPerFourTicks() {
        val board = boardOf(
            h(10, 2, red, Link.RIGHT), h(10, 3, yellow, Link.LEFT),
            h(5, 6, blue, Link.DOWN), h(6, 6, yellow, Link.UP),
            h(8, 0, red),
            v(0, 7, yellow),
        )
        val e = inPhase(board, Phase.FALLING, 3)
        for (expected in intArrayOf(2, 1, 0)) {
            e.step()
            assertEquals(expected, e.state.phaseTicksLeft)
            assertEquals(Cell.Half(red, Link.RIGHT), e.state.board[10, 2])
        }
        e.step() // tick 4: everything moves one row
        assertEquals(3, e.state.phaseTicksLeft)
        assertEquals(Cell.Half(red, Link.RIGHT), e.state.board[11, 2])
        assertEquals(Cell.Half(yellow, Link.LEFT), e.state.board[11, 3])
        assertEquals(Cell.Empty, e.state.board[10, 2])
        assertEquals(Cell.Half(blue, Link.DOWN), e.state.board[6, 6])
        assertEquals(Cell.Half(yellow, Link.UP), e.state.board[7, 6])
        assertEquals(Cell.Half(red, Link.NONE), e.state.board[9, 0])
        e.run(16) // tick 20: fifth fall, the pair is on the floor
        assertEquals(Cell.Half(red, Link.RIGHT), e.state.board[15, 2])
        assertEquals(Phase.FALLING, e.state.phase)
        e.run(8) // tick 28: seventh fall, the single is on the floor
        assertEquals(Cell.Half(red, Link.NONE), e.state.board[15, 0])
        assertEquals(Cell.Half(red, Link.RIGHT), e.state.board[15, 2])
        assertEquals(Phase.FALLING, e.state.phase)
        e.run(8) // tick 36: ninth fall, the vertical pair is down
        assertEquals(Cell.Half(blue, Link.DOWN), e.state.board[14, 6])
        assertEquals(Cell.Half(yellow, Link.UP), e.state.board[15, 6])
        assertEquals(Phase.SPAWN_DELAY, e.state.phase)
        assertEquals(10, e.state.phaseTicksLeft)
        assertEquals(36, e.state.tick)
    }

    @Test
    fun fallingPairStaysIfOneHalfIsSupported() {
        val board = boardOf(h(14, 2, red, Link.RIGHT), h(14, 3, yellow, Link.LEFT), v(15, 3, blue), v(0, 7, yellow))
        assertEquals(false, BoardRules.hasUnsupported(board))
        val e = inPhase(board, Phase.FALLING, 0)
        e.step()
        assertEquals(Phase.SPAWN_DELAY, e.state.phase)
        assertEquals(Cell.Half(red, Link.RIGHT), e.state.board[14, 2])
    }

    @Test
    fun halfOnTopOfLoosePairIsLoose() {
        val board = boardOf(
            h(10, 2, red, Link.RIGHT), h(10, 3, yellow, Link.LEFT), h(9, 3, blue),
        )
        assertTrue(BoardRules.hasUnsupported(board))
        val fallen = BoardRules.fallOneRow(board)
        assertEquals(Cell.Half(blue, Link.NONE), fallen[10, 3])
        assertEquals(Cell.Half(red, Link.RIGHT), fallen[11, 2])
    }

    @Test
    fun winWhenLastVirusCleared() {
        val board = boardOf(v(15, 0, red), v(15, 1, red), v(15, 2, red))
        val e = control(board, red, blue)
        e.step(listOf(Action.HARD))
        e.run(19)
        assertEquals(Phase.CLEARING, e.state.phase)
        assertEquals(GameResult.InProgress, e.result)
        assertEquals(listOf(GameEvent.Won), e.step())
        assertEquals(21, e.state.tick)
        assertEquals(Phase.ENDED, e.state.phase)
        assertEquals(GameResult.Won, e.result)
        assertEquals(0, e.state.virusesLeft)
        assertEquals(3, e.state.stats.virusesCleared)
        val hash = e.stateHash()
        assertEquals(emptyList(), e.step(listOf(Action.LEFT)))
        assertEquals(21, e.state.tick)
        assertEquals(21, e.state.stats.ticks)
        assertEquals(hash, e.stateHash())
    }

    @Test
    fun loseWhenSpawnCellsBlocked() {
        val board = boardOf(v(0, 4, red), v(5, 7, yellow))
        val e = inPhase(board, Phase.SPAWN_DELAY, 2)
        assertEquals(emptyList(), e.step())
        assertEquals(listOf(GameEvent.Lost), e.step())
        assertEquals(Phase.ENDED, e.state.phase)
        assertEquals(GameResult.Lost, e.result)
        assertNull(e.state.capsule)
        assertEquals(1, e.state.stats.capsulesUsed)
        assertEquals(emptyList(), e.step())
        assertEquals(2, e.state.tick)
    }

    @Test
    fun breakOrphanLinksKeepsIntactPairs() {
        val board = boardOf(
            h(15, 0, red, Link.RIGHT), h(15, 1, blue, Link.LEFT),
            h(13, 3, red, Link.DOWN), h(14, 3, blue, Link.UP),
            h(15, 5, red, Link.LEFT), h(12, 6, red, Link.UP), h(11, 7, red, Link.DOWN),
        )
        val b = BoardRules.breakOrphanLinks(board)
        assertEquals(board[15, 0], b[15, 0])
        assertEquals(board[14, 3], b[14, 3])
        assertEquals(Cell.Half(red, Link.NONE), b[15, 5])
        assertEquals(Cell.Half(red, Link.NONE), b[12, 6])
        assertEquals(Cell.Half(red, Link.NONE), b[11, 7])
    }

    @Test
    fun findLinesMixesVirusesAndHalvesAndIgnoresShortRuns() {
        val board = boardOf(
            v(15, 0, red), h(15, 1, red), h(15, 2, red), v(15, 3, red), h(15, 4, red),
            h(14, 0, blue), h(13, 0, blue), h(12, 0, blue),
            h(14, 7, yellow), h(13, 7, yellow), v(12, 7, yellow),
        )
        assertEquals(cells((15 to 0), (15 to 1), (15 to 2), (15 to 3), (15 to 4)), BoardRules.findLines(board))
    }

    @Test
    fun verticalLineOfFour() {
        val board = boardOf(h(15, 2, blue), h(14, 2, blue), h(13, 2, blue), v(12, 2, blue), h(11, 2, blue))
        assertEquals(cells((11 to 2), (12 to 2), (13 to 2), (14 to 2), (15 to 2)), BoardRules.findLines(board))
    }

    @Test
    fun sameSeedGivesSameHashesEvery60Ticks() {
        fun play(seed: Long): Pair<List<Long>, List<List<GameEvent>>> {
            val e = Engine.create(seed, 5, Speed.HI)
            val hashes = ArrayList<Long>()
            val events = ArrayList<List<GameEvent>>()
            for (t in 1..600) {
                val inputs = ArrayList<Action>()
                if (t % 11 == 0) inputs.add(Action.LEFT)
                if (t % 13 == 0) inputs.add(Action.RIGHT)
                if (t % 17 == 0) inputs.add(Action.ROT_CW)
                if (t % 19 == 0) inputs.add(Action.ROT_CCW)
                if (t % 7 == 0) inputs.add(Action.SOFT)
                if (t % 29 == 0) inputs.add(Action.HARD)
                events.add(e.step(inputs))
                if (t % EngineConfig.HASH_INTERVAL_TICKS == 0) hashes.add(e.stateHash())
            }
            return hashes to events
        }
        val a = play(12345L)
        val b = play(12345L)
        assertEquals(10, a.first.size)
        assertEquals(a.first, b.first)
        assertEquals(a.second, b.second)
        assertNotEquals(a.first, play(54321L).first)
        assertTrue(a.second.flatten().any { it == GameEvent.CapsuleLocked })
    }
}

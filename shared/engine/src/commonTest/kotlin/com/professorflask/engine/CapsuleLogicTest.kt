package com.professorflask.engine

import com.professorflask.rng.MatchRng
import com.professorflask.rng.Rng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CapsuleLogicTest {
    private fun start(board: Board = Board.EMPTY, speed: Speed = Speed.MED, seed: Long = 1L): EngineState {
        val rng = MatchRng(seed)
        return CapsuleLogic.initial(board, rng, speed).state
    }

    private fun boardWith(vararg cells: Pair<Position, Cell>): Board {
        var b = Board.EMPTY
        for ((p, c) in cells) b = b.with(p.row, p.col, c)
        return b
    }

    private fun wall(row: Int, col: Int) = Position(row, col) to Cell.Virus(CapsuleColor.RED)

    private fun place(s: EngineState, row: Int, col: Int, rot: Rotation): EngineState =
        s.copy(
            capsule = s.capsule!!.copy(
                row = row, col = col, rotation = rot, gravityCounter = 0,
                lockTimer = EngineConfig.LOCK_DELAY, lockResets = 0,
            ),
        )

    private fun ctl(s: EngineState, vararg a: Action) = CapsuleLogic.control(s, a.toList())

    private fun isHorizontal(r: Rotation) = r == Rotation.HORIZONTAL_AB || r == Rotation.HORIZONTAL_BA

    @Test
    fun firstCapsuleAtCreate() {
        val s = start()
        assertEquals(Phase.CONTROL, s.phase)
        assertEquals(0, s.tick)
        assertEquals(1, s.stats.capsulesUsed)
        val c = s.capsule!!
        assertEquals(listOf(Position(0, 3), Position(0, 4)), c.halves().map { it.pos })
        assertEquals(EngineConfig.initialInterval(Speed.MED), s.gravityInterval)
        assertEquals(10, s.capsulesUntilSpeedup)
    }

    @Test
    fun spawnShowsPreviewThenDrawsNew() {
        val s = start()
        val preview = s.next
        val locked = ctl(s, Action.HARD).state
        val s2 = CapsuleLogic.spawn(locked, Speed.MED)
        assertEquals(preview, s2.state.capsule!!.colors)
        assertEquals(2, s2.state.stats.capsulesUsed)
        assertEquals(listOf(GameEvent.CapsuleSpawned), s2.events)
    }

    @Test
    fun bagHasNinePairsEveryNineCapsules() {
        var s = start()
        val drawn = ArrayList<CapsulePair>()
        drawn.add(s.capsule!!.colors)
        repeat(26) {
            drawn.add(s.next)
            s = CapsuleLogic.spawn(s.copy(board = Board.EMPTY), Speed.MED).state
        }
        for (g in 0 until 3) {
            val group = drawn.subList(g * 9, g * 9 + 9)
            assertEquals(9, group.toSet().size, "group $g")
        }
    }

    @Test
    fun bagIsDeterministicAndSeedDependent() {
        val a = CapsuleLogic.newBag(Rng(5))
        assertEquals(a, CapsuleLogic.newBag(Rng(5)))
        assertEquals(9, a.toSet().size)
        assertTrue((1L..20L).any { CapsuleLogic.newBag(Rng(it)) != a })
    }

    @Test
    fun spawnBlockedIsLoss() {
        for (blocked in listOf(Position(0, 3), Position(0, 4))) {
            val s = start(boardWith(blocked to Cell.Virus(CapsuleColor.BLUE)))
            assertEquals(GameResult.Lost, s.result)
            assertEquals(Phase.ENDED, s.phase)
            assertNull(s.capsule)
            assertEquals(0, s.stats.capsulesUsed)
        }
        val out = CapsuleLogic.spawn(start(boardWith(Position(0, 4) to Cell.Virus(CapsuleColor.BLUE))), Speed.MED)
        assertEquals(listOf(GameEvent.Lost), out.events)
    }

    @Test
    fun shiftsAndWalls() {
        var s = start()
        s = ctl(s, Action.LEFT, Action.LEFT, Action.LEFT).state
        assertEquals(0, s.capsule!!.col)
        s = ctl(s, Action.LEFT).state
        assertEquals(0, s.capsule!!.col)
        s = ctl(s, Action.RIGHT).state
        assertEquals(1, s.capsule!!.col)
        s = place(s, 0, 6, Rotation.HORIZONTAL_AB)
        s = ctl(s, Action.RIGHT).state
        assertEquals(6, s.capsule!!.col)
        val blocked = start(boardWith(wall(0, 5)))
        assertEquals(3, ctl(blocked, Action.RIGHT).state.capsule!!.col)
    }

    @Test
    fun rotationCycleClockwiseAndCounter() {
        var s = place(start(), 5, 3, Rotation.HORIZONTAL_AB)
        val cw = ArrayList<Rotation>()
        repeat(4) {
            s = ctl(s, Action.ROT_CW).state
            cw.add(s.capsule!!.rotation)
        }
        assertEquals(
            listOf(Rotation.VERTICAL_AB, Rotation.HORIZONTAL_BA, Rotation.VERTICAL_BA, Rotation.HORIZONTAL_AB),
            cw,
        )
        val ccw = ArrayList<Rotation>()
        repeat(4) {
            s = ctl(s, Action.ROT_CCW).state
            ccw.add(s.capsule!!.rotation)
        }
        assertEquals(
            listOf(Rotation.VERTICAL_BA, Rotation.HORIZONTAL_BA, Rotation.VERTICAL_AB, Rotation.HORIZONTAL_AB),
            ccw,
        )
        assertEquals(5, s.capsule!!.row)
        assertEquals(3, s.capsule!!.col)
    }

    @Test
    fun rotationPivotIsBottomLeft() {
        val c = ctl(place(start(), 5, 3, Rotation.HORIZONTAL_AB), Action.ROT_CW).state.capsule!!
        val h = c.halves()
        assertEquals(Position(4, 3), h[0].pos)
        assertEquals(Position(5, 3), h[1].pos)
        assertEquals(Link.DOWN, h[0].link)
    }

    @Test
    fun horizontalToVerticalCancelledWhenTopOccupied() {
        for (dir in listOf(Action.ROT_CW, Action.ROT_CCW)) {
            val s = place(start(boardWith(wall(4, 3))), 5, 3, Rotation.HORIZONTAL_AB)
            assertEquals(Rotation.HORIZONTAL_AB, ctl(s, dir).state.capsule!!.rotation)
        }
    }

    @Test
    fun horizontalToVerticalCancelledAtTopRow() {
        val s = start()
        assertEquals(Rotation.HORIZONTAL_AB, ctl(s, Action.ROT_CW).state.capsule!!.rotation)
        assertEquals(Rotation.HORIZONTAL_AB, ctl(s, Action.ROT_CCW).state.capsule!!.rotation)
    }

    @Test
    fun verticalToHorizontalFreeRightNoShift() {
        val s = place(start(), 5, 3, Rotation.VERTICAL_AB)
        val c = ctl(s, Action.ROT_CW).state.capsule!!
        assertEquals(Rotation.HORIZONTAL_BA, c.rotation)
        assertEquals(3, c.col)
    }

    @Test
    fun verticalToHorizontalShiftsLeftWhenRightOccupied() {
        for (dir in listOf(Action.ROT_CW, Action.ROT_CCW)) {
            val s = place(start(boardWith(wall(5, 4))), 5, 3, Rotation.VERTICAL_AB)
            val c = ctl(s, dir).state.capsule!!
            assertTrue(isHorizontal(c.rotation))
            assertEquals(2, c.col)
        }
    }

    @Test
    fun verticalToHorizontalShiftsLeftAtRightWall() {
        val s = place(start(), 5, 7, Rotation.VERTICAL_BA)
        val c = ctl(s, Action.ROT_CW).state.capsule!!
        assertEquals(Rotation.HORIZONTAL_AB, c.rotation)
        assertEquals(6, c.col)
    }

    @Test
    fun verticalToHorizontalCancelledWhenShiftBlocked() {
        val s = place(start(boardWith(wall(5, 4), wall(5, 2))), 5, 3, Rotation.VERTICAL_AB)
        val c = ctl(s, Action.ROT_CW).state.capsule!!
        assertEquals(Rotation.VERTICAL_AB, c.rotation)
        assertEquals(3, c.col)
        // at the left wall there is no cell to shift into
        val s2 = place(start(boardWith(wall(5, 1))), 5, 0, Rotation.VERTICAL_AB)
        val c2 = ctl(s2, Action.ROT_CCW).state.capsule!!
        assertEquals(Rotation.VERTICAL_AB, c2.rotation)
        assertEquals(0, c2.col)
    }

    @Test
    fun gravityMovesByInterval() {
        var s = start()
        repeat(24) { s = ctl(s).state }
        assertEquals(0, s.capsule!!.row)
        s = ctl(s).state
        assertEquals(1, s.capsule!!.row)
        assertEquals(0, s.capsule!!.gravityCounter)
    }

    @Test
    fun softDropMovesOneRowAndResetsCounter() {
        var s = start()
        repeat(10) { s = ctl(s).state }
        s = ctl(s, Action.SOFT).state
        assertEquals(1, s.capsule!!.row)
        // the counter was reset by SOFT; the same tick then counts one gravity tick
        assertEquals(1, s.capsule!!.gravityCounter)
    }

    @Test
    fun softOnGroundLocksAtOnce() {
        val s = place(start(), 15, 3, Rotation.HORIZONTAL_AB)
        val out = ctl(s, Action.SOFT)
        assertEquals(listOf(GameEvent.CapsuleLocked), out.events)
        assertNull(out.state.capsule)
        assertTrue(out.state.board[15, 3] is Cell.Half)
    }

    @Test
    fun hardDropLocksInSameTickAndIgnoresRest() {
        val s = start()
        val c = s.capsule!!
        val out = ctl(s, Action.HARD, Action.LEFT, Action.SOFT)
        assertEquals(listOf(GameEvent.CapsuleLocked), out.events)
        assertNull(out.state.capsule)
        assertEquals(Cell.Half(c.colors.first, Link.RIGHT), out.state.board[15, 3])
        assertEquals(Cell.Half(c.colors.second, Link.LEFT), out.state.board[15, 4])
        assertEquals(Phase.SPAWN_DELAY, out.state.phase)
    }

    @Test
    fun hardDropVerticalOnBottomLocksWithLinks() {
        val s = place(start(), 15, 2, Rotation.VERTICAL_AB)
        val out = ctl(s, Action.HARD)
        val a = s.capsule!!.colors
        assertEquals(Cell.Half(a.first, Link.DOWN), out.state.board[14, 2])
        assertEquals(Cell.Half(a.second, Link.UP), out.state.board[15, 2])
    }

    @Test
    fun hardDropStopsOnObstacle() {
        val out = ctl(start(boardWith(wall(10, 3))), Action.HARD).state
        assertTrue(out.board[9, 3] is Cell.Half)
        assertTrue(out.board[9, 4] is Cell.Half)
    }

    @Test
    fun lockDelayLocksAfterFifteenGroundedTicks() {
        var s = place(start(), 15, 3, Rotation.HORIZONTAL_AB)
        repeat(14) {
            val o = ctl(s)
            assertTrue(o.events.isEmpty())
            s = o.state
        }
        assertEquals(1, s.capsule!!.lockTimer)
        assertEquals(listOf(GameEvent.CapsuleLocked), ctl(s).events)
    }

    @Test
    fun landingByGravityStartsFullLockDelay() {
        var s = place(start(speed = Speed.HI), 14, 3, Rotation.HORIZONTAL_AB)
        repeat(15) { s = ctl(s).state }
        assertEquals(15, s.capsule!!.row)
        assertEquals(EngineConfig.LOCK_DELAY, s.capsule!!.lockTimer)
        repeat(14) { s = ctl(s).state }
        assertEquals(listOf(GameEvent.CapsuleLocked), ctl(s).events)
    }

    @Test
    fun shiftOnGroundResetsLockDelayUpToFiveTimes() {
        var s = place(start(), 15, 3, Rotation.HORIZONTAL_AB)
        repeat(5) { i ->
            s = ctl(s).state
            s = ctl(s, if (i % 2 == 0) Action.LEFT else Action.RIGHT).state
            assertEquals(i + 1, s.capsule!!.lockResets)
            assertEquals(EngineConfig.LOCK_DELAY - 1, s.capsule!!.lockTimer)
        }
        val before = s.capsule!!
        s = ctl(s, Action.LEFT).state
        assertEquals(5, s.capsule!!.lockResets)
        assertEquals(before.col - 1, s.capsule!!.col)
        assertEquals(before.lockTimer - 1, s.capsule!!.lockTimer)
        var ticks = 0
        while (s.capsule != null) {
            s = ctl(s).state
            ticks++
        }
        assertEquals(before.lockTimer - 1, ticks)
    }

    @Test
    fun rotationOnGroundResetsLockDelay() {
        val s = place(start(), 15, 3, Rotation.VERTICAL_AB)
        val c = ctl(s, Action.ROT_CW).state.capsule!!
        assertEquals(1, c.lockResets)
        assertEquals(EngineConfig.LOCK_DELAY - 1, c.lockTimer)
    }

    @Test
    fun cancelledActionsDoNotSpendResets() {
        val atWall = place(start(), 15, 0, Rotation.HORIZONTAL_AB)
        val c1 = ctl(atWall, Action.LEFT, Action.ROT_CW).state.capsule!!
        assertEquals(1, c1.lockResets) // LEFT is blocked and free; only the rotation counted
        val blocked = place(start(boardWith(wall(14, 3))), 15, 3, Rotation.HORIZONTAL_AB)
        val c2 = ctl(
            blocked, Action.ROT_CW, Action.ROT_CCW, Action.LEFT, Action.LEFT, Action.LEFT, Action.LEFT,
        ).state.capsule!!
        assertEquals(3, c2.lockResets)
        assertEquals(0, c2.col)
    }

    @Test
    fun shiftOffLedgeRestoresFreeFall() {
        val s = place(start(boardWith(wall(15, 3), wall(15, 4))), 14, 3, Rotation.HORIZONTAL_AB)
        assertTrue(CapsuleLogic.isGrounded(s.board, s.capsule!!))
        val moved = ctl(s, Action.LEFT, Action.LEFT, Action.LEFT).state.capsule!!
        assertFalse(CapsuleLogic.isGrounded(s.board, moved))
        assertEquals(EngineConfig.LOCK_DELAY, moved.lockTimer)
    }

    @Test
    fun controlIsNoOpOutsideControlPhase() {
        val ended = start().copy(phase = Phase.ENDED, capsule = null)
        val out = CapsuleLogic.control(ended, listOf(Action.HARD))
        assertEquals(ended, out.state)
        assertTrue(out.events.isEmpty())
    }

    @Test
    fun speedUpEveryTenCapsulesWithMinimum() {
        for (speed in Speed.entries) {
            var s = start(speed = speed)
            val init = EngineConfig.initialInterval(speed)
            val min = EngineConfig.minInterval(speed)
            for (n in 1..400) {
                assertEquals(n, s.stats.capsulesUsed)
                assertEquals(maxOf(min, init - (n - 1) / 10), s.gravityInterval, "n=$n $speed")
                assertEquals(10 - (n - 1) % 10, s.capsulesUntilSpeedup)
                s = CapsuleLogic.spawn(s.copy(board = Board.EMPTY), speed).state
            }
            assertEquals(min, s.gravityInterval)
        }
        var s = start(speed = Speed.MED)
        val seen = ArrayList<Int>()
        for (n in 1..21) {
            seen.add(s.gravityInterval)
            s = CapsuleLogic.spawn(s.copy(board = Board.EMPTY), Speed.MED).state
        }
        assertEquals(25, seen[9])
        assertEquals(24, seen[10])
        assertEquals(23, seen[20])
    }

    @Test
    fun determinism() {
        assertEquals(start(seed = 9), start(seed = 9))
    }

    @Test
    fun rngSnapshotTracksCapsulesStreamAndLeavesOthers() {
        val rng = MatchRng(7L)
        val fresh = rng.snapshot()
        val s0 = CapsuleLogic.initial(Board.EMPTY, rng, Speed.MED).state
        assertEquals(rng.snapshot(), s0.rng)
        assertEquals(fresh.viruses, s0.rng.viruses)
        assertEquals(fresh.garbage, s0.rng.garbage)
        // Draining the first bag (7 more spawns) reshuffles from the stored stream state.
        var s = s0
        repeat(7) { s = CapsuleLogic.spawn(s.copy(board = Board.EMPTY), Speed.MED).state }
        val before = s.rng.capsules
        val expectedBag = CapsuleLogic.newBag(com.professorflask.rng.Rng.fromSnapshot(before))
        val after = CapsuleLogic.spawn(s.copy(board = Board.EMPTY), Speed.MED).state
        assertEquals(expectedBag, after.bag)
        assertTrue(after.rng.capsules != before)
        assertEquals(fresh.garbage, after.rng.garbage)
    }
}

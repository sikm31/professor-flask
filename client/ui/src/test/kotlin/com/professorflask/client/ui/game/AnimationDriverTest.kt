package com.professorflask.client.ui.game

import com.professorflask.client.render.RenderCell
import com.professorflask.engine.Board
import com.professorflask.engine.CapsuleColor
import com.professorflask.engine.CapsulePair
import com.professorflask.engine.Cell
import com.professorflask.engine.GameEvent
import com.professorflask.engine.GameResult
import com.professorflask.engine.GameView
import com.professorflask.engine.Link
import com.professorflask.engine.MatchStats
import com.professorflask.engine.Phase
import com.professorflask.engine.Position
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AnimationDriverTest {
    private fun view(
        tick: Int,
        board: Board,
        phase: Phase,
        clearing: List<Position> = emptyList(),
    ) = GameView(
        tick = tick, board = board, clearing = clearing, capsule = null,
        next = CapsulePair(CapsuleColor.RED, CapsuleColor.BLUE), phase = phase, phaseTicksLeft = 0,
        chain = 0, virusesLeft = board.virusCount(), gravityInterval = 25,
        result = GameResult.InProgress, stats = MatchStats(ticks = tick),
    )

    private val red = Cell.Half(CapsuleColor.RED, Link.NONE)

    @Test
    fun `cleared cells become ghosts and chain 2 flashes`() {
        val cells = listOf(Position(15, 0), Position(15, 1), Position(15, 2), Position(15, 3))
        var board = Board.EMPTY
        for (p in cells) board = board.with(p.row, p.col, Cell.Virus(CapsuleColor.RED))
        val driver = AnimationDriver()
        driver.reset(view(0, Board.EMPTY, Phase.CONTROL))
        driver.onTick(view(1, board, Phase.CLEARING, cells), listOf(GameEvent.Cleared(chain = 1, cells = cells, viruses = 4)))
        assertEquals(4, driver.animation.clearCount)
        assertEquals(0, driver.animation.flashChain)
        driver.onTick(view(2, board, Phase.CLEARING, cells), listOf(GameEvent.Cleared(chain = 2, cells = cells, viruses = 0)))
        assertEquals(2, driver.animation.flashChain)
    }

    @Test
    fun `a half moving down one row in the falling phase is animated`() {
        val before = Board.EMPTY.with(10, 3, red)
        val after = Board.EMPTY.with(11, 3, red)
        val driver = AnimationDriver()
        driver.reset(view(0, before, Phase.FALLING))
        driver.onTick(view(1, before, Phase.FALLING), emptyList())
        assertEquals(0, driver.animation.fallCount)
        driver.onTick(view(2, after, Phase.FALLING), emptyList())
        assertEquals(1, driver.animation.fallCount)
    }

    @Test
    fun `a stack of identical halves falling together animates every half`() {
        val before = Board.EMPTY.with(8, 2, red).with(9, 2, red)
        val after = Board.EMPTY.with(9, 2, red).with(10, 2, red)
        val driver = AnimationDriver()
        driver.reset(view(0, before, Phase.FALLING))
        driver.onTick(view(1, after, Phase.FALLING), emptyList())
        assertEquals(2, driver.animation.fallCount)
    }

    @Test
    fun `supported halves and board changes outside the falling phase are not falls`() {
        val before = Board.EMPTY.with(15, 3, red)
        val driver = AnimationDriver()
        driver.reset(view(0, before, Phase.FALLING))
        driver.onTick(view(1, Board.EMPTY.with(15, 3, red).with(15, 4, red), Phase.FALLING), emptyList())
        assertEquals(0, driver.animation.fallCount)
        // Lock in CONTROL: new cells appear, not a fall.
        val driver2 = AnimationDriver()
        driver2.reset(view(0, Board.EMPTY, Phase.CONTROL))
        driver2.onTick(view(1, Board.EMPTY.with(14, 0, red), Phase.CONTROL), emptyList())
        assertEquals(0, driver2.animation.fallCount)
    }

    @Test
    fun `adapter blanks clearing cells while the phase lasts`() {
        val cells = listOf(Position(15, 0), Position(15, 1))
        val board = Board.EMPTY
            .with(15, 0, Cell.Virus(CapsuleColor.RED))
            .with(15, 1, red)
            .with(15, 5, Cell.Virus(CapsuleColor.BLUE))
        val adapter = BoardAdapter()
        val clearing = adapter.adapt(view(1, board, Phase.CLEARING, cells))
        assertTrue(RenderCell.isEmpty(clearing.cell(15, 0)))
        assertTrue(RenderCell.isEmpty(clearing.cell(15, 1)))
        assertEquals(RenderCell.KIND_VIRUS, RenderCell.kind(clearing.cell(15, 5)))
        val normal = adapter.adapt(view(2, board, Phase.CONTROL))
        assertEquals(RenderCell.KIND_VIRUS, RenderCell.kind(normal.cell(15, 0)))
    }
}

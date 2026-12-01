package com.professorflask.client.ui.game

import com.professorflask.client.render.PillColor
import com.professorflask.client.render.RenderBoard
import com.professorflask.client.render.RenderCapsule
import com.professorflask.client.render.RenderCell
import com.professorflask.client.render.RenderNext
import com.professorflask.engine.Board
import com.professorflask.engine.CapsuleColor
import com.professorflask.engine.Cell
import com.professorflask.engine.GameView
import com.professorflask.engine.Link
import com.professorflask.engine.Phase
import com.professorflask.client.render.Link as RenderLink

/**
 * Converts [GameView] to [RenderBoard]. Two cell buffers are used alternately (double buffering):
 * the previously returned board is never modified while the UI may still be drawing it, and no
 * array is allocated per call. Single-threaded (main thread).
 */
class BoardAdapter {
    private val buffers = arrayOf(IntArray(Board.WIDTH * Board.HEIGHT), IntArray(Board.WIDTH * Board.HEIGHT))
    private var current = 1

    /** Fills the back buffer from [view] and returns a board backed by it. */
    fun adapt(view: GameView): RenderBoard {
        current = 1 - current
        val cells = buffers[current]
        val board = view.board
        var i = 0
        for (row in 0 until Board.HEIGHT) {
            for (col in 0 until Board.WIDTH) {
                cells[i++] = board[row, col].toRender()
            }
        }
        if (view.phase == Phase.CLEARING) {
            // The engine keeps clearing cells on the board for the whole phase; the animation draws them
            // as ghosts, so they are blanked here to avoid drawing them twice.
            for (p in view.clearing) cells[p.row * Board.WIDTH + p.col] = RenderCell.EMPTY
        }
        val capsule = capsuleOf(view)
        val next = RenderNext(view.next.first.toPill(), view.next.second.toPill())
        return RenderBoard(Board.WIDTH, Board.HEIGHT, cells, capsule, next)
    }
}

/** The active capsule of [view] in render form, or null. */
internal fun capsuleOf(view: GameView): RenderCapsule? = view.capsule?.let { c ->
    val halves = c.halves()
    val a = halves[0]
    val b = halves[1]
    RenderCapsule(a.pos.row, a.pos.col, a.color.toPill(), b.pos.row, b.pos.col, b.color.toPill())
}

/** Packed render cell of an engine cell. */
internal fun Cell.toRender(): Int = when (this) {
    Cell.Empty -> RenderCell.EMPTY
    is Cell.Virus -> RenderCell.virus(color.toPill())
    is Cell.Half -> RenderCell.half(color.toPill(), link.toRender())
}

internal fun CapsuleColor.toPill(): PillColor = when (this) {
    CapsuleColor.RED -> PillColor.RED
    CapsuleColor.YELLOW -> PillColor.YELLOW
    CapsuleColor.BLUE -> PillColor.BLUE
}

internal fun Link.toRender(): RenderLink = when (this) {
    Link.NONE -> RenderLink.NONE
    Link.LEFT -> RenderLink.LEFT
    Link.RIGHT -> RenderLink.RIGHT
    Link.UP -> RenderLink.UP
    Link.DOWN -> RenderLink.DOWN
}

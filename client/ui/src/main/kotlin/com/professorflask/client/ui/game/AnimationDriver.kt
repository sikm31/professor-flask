package com.professorflask.client.ui.game

import com.professorflask.client.render.AnimationState
import com.professorflask.engine.Board
import com.professorflask.engine.Cell
import com.professorflask.engine.GameEvent
import com.professorflask.engine.GameView
import com.professorflask.engine.Phase

/**
 * Feeds [AnimationState] from engine ticks: call [reset] with the initial view, then [onTick] after every
 * engine step with the new view and the step's events. Single-threaded (main thread).
 *
 * - clearing: on [GameEvent.Cleared] every cell of the event becomes a ghost (the engine keeps those cells on
 *   the board for the whole phase, [BoardAdapter] blanks them in the render board); chain 2+ starts a flash;
 * - falling: the engine moves unsupported halves one row per step in [Phase.FALLING]; comparing the board before
 *   and after such a step gives the halves that moved down one row.
 */
class AnimationDriver(val animation: AnimationState = AnimationState()) {
    private var prevBoard: Board = Board.EMPTY
    private var prevPhase: Phase = Phase.CONTROL

    fun reset(view: GameView) {
        prevBoard = view.board
        prevPhase = view.phase
        animation.advance(view.tick, capsuleOf(view))
    }

    fun onTick(view: GameView, events: List<GameEvent>) {
        val tick = view.tick
        animation.advance(tick, capsuleOf(view))
        for (event in events) {
            if (event is GameEvent.Cleared) {
                for (p in event.cells) animation.addClearing(p.row, p.col, view.board[p.row, p.col].toRender(), tick)
                if (event.chain >= 2) animation.flash(event.chain, tick)
            }
        }
        if (prevPhase == Phase.FALLING && prevBoard !== view.board) detectFalls(prevBoard, view.board, tick)
        prevBoard = view.board
        prevPhase = view.phase
    }

    /** A half moved down iff it is a half, the same cell is one row below afterwards and that spot was free or also moved. */
    private fun detectFalls(old: Board, new: Board, tick: Int) {
        for (col in 0 until Board.WIDTH) {
            var movedBelow = false
            for (row in Board.HEIGHT - 2 downTo 0) {
                val cell = old[row, col]
                val moved = cell is Cell.Half && new[row + 1, col] == cell &&
                    (old[row + 1, col] == Cell.Empty || movedBelow)
                if (moved) animation.addFall(col, row, row + 1, cell.toRender(), tick)
                movedBelow = moved
            }
        }
    }
}

package com.professorflask.client.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Scripted scene that imitates what the engine will report: a capsule falls and shifts, lands,
 * clears 4 reds, the leftover half falls and completes 4 blues (chain 2 -> flash). Loops forever.
 * It is a stand-in for the engine, only for demo/preview; production code reports events from the game loop.
 */
internal class DemoScript(private val anim: AnimationState) {
    private val cols = RenderBoard.COLS
    private val cells = IntArray(cols * RenderBoard.ROWS)
    var active: RenderCapsule? = null
        private set

    private val red = RenderCell.virus(PillColor.RED)
    private val blue = RenderCell.virus(PillColor.BLUE)
    private val blueHalf = RenderCell.half(PillColor.BLUE)

    fun board() = RenderBoard(cols, RenderBoard.ROWS, cells.copyOf(), active)

    /** Resets the scene; returns the tick at which the loop restarts. */
    fun reset() {
        cells.fill(0)
        val bottom = 15 * cols
        for (c in 0..2) cells[bottom + c] = red
        for (c in 4..6) cells[bottom + c] = blue
        cells[bottom + 7] = RenderCell.virus(PillColor.YELLOW)
        cells[14 * cols + 7] = RenderCell.virus(PillColor.YELLOW)
        active = capsuleAt(0, 4)
    }

    private fun capsuleAt(row: Int, col: Int) =
        RenderCapsule(row, col, PillColor.BLUE, row + 1, col, PillColor.RED)

    /** Applies the script for [t] (ticks since loop start). Returns true when the board changed. */
    fun step(t: Int): Boolean {
        if (t == 0) {
            reset()
            anim.advance(t, active)
            return true
        }
        var changed = false
        if (t <= 84 && t % 6 == 0) {
            val row = t / 6
            val col = if (t >= 24) 3 else 4
            active = capsuleAt(row, col)
            changed = true
        }
        anim.advance(t, active)
        when (t) {
            90 -> { // lock + first clear (4 reds in the bottom row)
                active = null
                val bottom = 15 * cols
                for (c in 0..3) {
                    val cell = if (c == 3) RenderCell.half(PillColor.RED) else red
                    anim.addClearing(15, c, cell, t)
                    cells[bottom + c] = 0
                }
                cells[14 * cols + 3] = blueHalf
                changed = true
            }
            110 -> { // leftover half falls one row
                cells[14 * cols + 3] = 0
                cells[15 * cols + 3] = blueHalf
                anim.addFall(3, 14, 15, blueHalf, t)
                changed = true
            }
            114 -> { // second clear: chain 2
                val bottom = 15 * cols
                for (c in 3..6) {
                    anim.addClearing(15, c, cells[bottom + c], t)
                    cells[bottom + c] = 0
                }
                anim.flash(2, t)
                changed = true
            }
        }
        return changed
    }

    companion object {
        const val LOOP_TICKS = 150
    }
}

/** Runs [DemoScript] at 60 ticks/s from the frame clock; the fraction drives render-only interpolation. */
@Composable
fun AnimationDemo(modifier: Modifier = Modifier) {
    val anim = remember { AnimationState(AnimationParams()) }
    val script = remember { DemoScript(anim) }
    var board by remember { mutableStateOf(RenderBoard.empty()) }
    var tick by remember { mutableIntStateOf(0) }
    var fraction by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val tickNanos = 1_000_000_000L / 60
        var last = -1L
        var acc = 0L
        var t = 0
        script.step(0)
        board = script.board()
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last >= 0) acc += minOf(now - last, 100_000_000L)
                last = now
                while (acc >= tickNanos) {
                    acc -= tickNanos
                    t = (t + 1) % DemoScript.LOOP_TICKS
                    if (script.step(t)) board = script.board()
                    tick = t
                }
                fraction = acc.toFloat() / tickNanos
            }
        }
    }
    Column(
        modifier.background(Color.Black).padding(8.dp).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoardCanvas(board, animation = anim, tick = tick, fraction = fraction)
    }
}

@Preview(widthDp = 360, heightDp = 720, name = "Animation demo (interactive)")
@Composable
private fun AnimationDemoPreview() = AnimationDemo()

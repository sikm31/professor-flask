package com.professorflask.client.render

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Deterministic test boards for previews (virus count/zone as in the stage-1 decisions). */
internal object PreviewBoards {
    private val colors = PillColor.entries

    fun forLevel(level: Int): RenderBoard {
        val count = minOf(4 * (level + 1), 84)
        val top = when {
            level <= 14 -> 6
            level <= 16 -> 5
            level <= 18 -> 4
            else -> 3
        }
        val cols = RenderBoard.COLS
        val zone = (RenderBoard.ROWS - top) * cols
        val cells = IntArray(cols * RenderBoard.ROWS)
        for (i in 0 until count) {
            val idx = (i * 37) % zone
            val row = top + idx / cols
            val col = idx % cols
            // (col + 2*row) % 3: neighbours never share a colour, so no runs of 3.
            cells[row * cols + col] = RenderCell.virus(colors[(col + 2 * row) % 3])
        }
        // A few settled halves: a linked horizontal pair, a vertical pair and a single half.
        cells[2 * cols + 0] = RenderCell.half(PillColor.RED, Link.RIGHT)
        cells[2 * cols + 1] = RenderCell.half(PillColor.YELLOW, Link.LEFT)
        cells[1 * cols + 6] = RenderCell.half(PillColor.BLUE, Link.DOWN)
        cells[2 * cols + 6] = RenderCell.half(PillColor.BLUE, Link.UP)
        cells[2 * cols + 4] = RenderCell.half(PillColor.YELLOW)
        return RenderBoard(
            cols, RenderBoard.ROWS, cells,
            active = RenderCapsule(0, 3, PillColor.RED, 0, 4, PillColor.BLUE),
            next = RenderNext(PillColor.YELLOW, PillColor.RED),
        )
    }
}

@Composable
private fun PreviewScreen(board: RenderBoard) {
    Column(
        Modifier.background(Color.Black).padding(8.dp).fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        board.next?.let { NextCapsuleCanvas(it, Modifier.width(64.dp).padding(bottom = 8.dp)) }
        BoardCanvas(board)
    }
}

@Preview(widthDp = 360, heightDp = 720, name = "Level 0")
@Composable
private fun BoardLevel0Preview() = PreviewScreen(PreviewBoards.forLevel(0))

@Preview(widthDp = 360, heightDp = 720, name = "Level 20")
@Composable
private fun BoardLevel20Preview() = PreviewScreen(PreviewBoards.forLevel(20))

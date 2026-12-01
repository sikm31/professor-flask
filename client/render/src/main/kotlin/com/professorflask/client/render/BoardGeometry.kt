package com.professorflask.client.render

/**
 * Maps grid cells to pixel rectangles: square cells, board centred in the available area.
 * Mutable and reusable: [update] on size change, no allocation while drawing.
 */
class BoardGeometry(val cols: Int = RenderBoard.COLS, val rows: Int = RenderBoard.ROWS) {
    var cellSize: Float = 0f
        private set
    var originX: Float = 0f
        private set
    var originY: Float = 0f
        private set

    val boardWidth: Float get() = cellSize * cols
    val boardHeight: Float get() = cellSize * rows

    fun update(width: Float, height: Float) {
        cellSize = if (width <= 0f || height <= 0f) 0f else minOf(width / cols, height / rows)
        originX = (width - boardWidth) / 2f
        originY = (height - boardHeight) / 2f
    }

    fun left(col: Int): Float = originX + col * cellSize
    fun top(row: Int): Float = originY + row * cellSize
    fun right(col: Int): Float = left(col) + cellSize
    fun bottom(row: Int): Float = top(row) + cellSize
}

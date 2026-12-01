package com.professorflask.engine

/**
 * Pure board rules: line detection, link breaking, support analysis and one falling step.
 * All traversals run in fixed row-major (or bottom-up) order; nothing depends on hash iteration.
 */
internal object BoardRules {
    private const val MIN_LINE = 4

    private fun colorOf(cell: Cell): CapsuleColor? = when (cell) {
        is Cell.Virus -> cell.color
        is Cell.Half -> cell.color
        Cell.Empty -> null
    }

    /**
     * Cells that belong to a horizontal or vertical run of 4+ same-coloured cells (viruses and halves),
     * each cell once, in row-major order (row by row from the top, left to right).
     */
    fun findLines(board: Board): List<Position> {
        val marked = BooleanArray(Board.WIDTH * Board.HEIGHT)
        for (row in 0 until Board.HEIGHT) {
            var col = 0
            while (col < Board.WIDTH) {
                val color = colorOf(board[row, col])
                var end = col
                if (color != null) {
                    while (end + 1 < Board.WIDTH && colorOf(board[row, end + 1]) == color) end++
                    if (end - col + 1 >= MIN_LINE) for (c in col..end) marked[row * Board.WIDTH + c] = true
                }
                col = end + 1
            }
        }
        for (col in 0 until Board.WIDTH) {
            var row = 0
            while (row < Board.HEIGHT) {
                val color = colorOf(board[row, col])
                var end = row
                if (color != null) {
                    while (end + 1 < Board.HEIGHT && colorOf(board[end + 1, col]) == color) end++
                    if (end - row + 1 >= MIN_LINE) for (r in row..end) marked[r * Board.WIDTH + col] = true
                }
                row = end + 1
            }
        }
        val result = ArrayList<Position>()
        for (i in marked.indices) if (marked[i]) result.add(Position(i / Board.WIDTH, i % Board.WIDTH))
        return result
    }

    /** Removes [cells] from [board]. */
    fun remove(board: Board, cells: List<Position>): Board {
        var b = board
        for (p in cells) b = b.with(p.row, p.col, Cell.Empty)
        return b
    }

    /** Sets `link = NONE` for every half whose partner is no longer there. */
    fun breakOrphanLinks(board: Board): Board {
        var b = board
        for (row in 0 until Board.HEIGHT) {
            for (col in 0 until Board.WIDTH) {
                val cell = board[row, col]
                if (cell !is Cell.Half || cell.link == Link.NONE) continue
                val pr = when (cell.link) {
                    Link.UP -> row - 1
                    Link.DOWN -> row + 1
                    else -> row
                }
                val pc = when (cell.link) {
                    Link.LEFT -> col - 1
                    Link.RIGHT -> col + 1
                    else -> col
                }
                val back = when (cell.link) {
                    Link.LEFT -> Link.RIGHT
                    Link.RIGHT -> Link.LEFT
                    Link.UP -> Link.DOWN
                    else -> Link.UP
                }
                val partner = if (Board.inBounds(pr, pc)) board[pr, pc] else null
                if (!(partner is Cell.Half && partner.link == back)) b = b.with(row, col, cell.copy(link = Link.NONE))
            }
        }
        return b
    }

    /**
     * Marks halves that are not supported. Viruses never move and always count as supported.
     * A half is supported if it stands on the floor or on a supported cell; a horizontal pair is
     * supported if either of its halves is.
     */
    private fun unsupported(board: Board): BooleanArray {
        val stable = BooleanArray(Board.WIDTH * Board.HEIGHT)
        val base = BooleanArray(Board.WIDTH)
        for (row in Board.HEIGHT - 1 downTo 0) {
            for (col in 0 until Board.WIDTH) {
                base[col] = when (board[row, col]) {
                    Cell.Empty -> false
                    is Cell.Virus -> true
                    is Cell.Half -> row == Board.HEIGHT - 1 ||
                        (board[row + 1, col] != Cell.Empty && stable[(row + 1) * Board.WIDTH + col])
                }
            }
            for (col in 0 until Board.WIDTH) {
                val cell = board[row, col]
                stable[row * Board.WIDTH + col] = when {
                    cell is Cell.Virus -> true
                    cell is Cell.Half && cell.link == Link.LEFT -> base[col] || (col > 0 && base[col - 1])
                    cell is Cell.Half && cell.link == Link.RIGHT ->
                        base[col] || (col + 1 < Board.WIDTH && base[col + 1])
                    else -> base[col]
                }
            }
        }
        val loose = BooleanArray(Board.WIDTH * Board.HEIGHT)
        for (i in loose.indices) {
            loose[i] = board[i / Board.WIDTH, i % Board.WIDTH] is Cell.Half && !stable[i]
        }
        return loose
    }

    /** True if some half is not supported and would fall. */
    fun hasUnsupported(board: Board): Boolean = unsupported(board).any { it }

    /** Moves every unsupported half (pairs together) one row down, simultaneously. */
    fun fallOneRow(board: Board): Board {
        val loose = unsupported(board)
        var b = board
        for (i in loose.indices) if (loose[i]) b = b.with(i / Board.WIDTH, i % Board.WIDTH, Cell.Empty)
        for (row in Board.HEIGHT - 1 downTo 0) {
            for (col in 0 until Board.WIDTH) {
                if (loose[row * Board.WIDTH + col]) b = b.with(row + 1, col, board[row, col])
            }
        }
        return b
    }
}

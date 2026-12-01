package com.professorflask.engine

/**
 * Immutable 8x16 board. Row 0 is the top, row 15 is the bottom; column 0 is the left edge.
 *
 * Holds only fixed cells; the falling capsule is exposed separately as [ActiveCapsule].
 * Every modification returns a new board.
 */
public class Board private constructor(private val cells: Array<Cell>) {

    /** Returns the cell at ([row], [col]). Throws [IndexOutOfBoundsException] outside the board. */
    public operator fun get(row: Int, col: Int): Cell {
        if (!inBounds(row, col)) throw IndexOutOfBoundsException("($row,$col) is outside the board")
        return cells[row * WIDTH + col]
    }

    /** Returns the cell at [pos]. */
    public operator fun get(pos: Position): Cell = get(pos.row, pos.col)

    /** Returns a copy of this board with ([row], [col]) replaced by [cell]. */
    public fun with(row: Int, col: Int, cell: Cell): Board {
        if (!inBounds(row, col)) throw IndexOutOfBoundsException("($row,$col) is outside the board")
        val copy = cells.copyOf()
        copy[row * WIDTH + col] = cell
        return Board(copy)
    }

    /** All cells in row-major order (row 0 first, left to right); size is [WIDTH] x [HEIGHT]. */
    public fun toList(): List<Cell> = cells.asList().toList()

    /** Number of viruses currently on the board. */
    public fun virusCount(): Int = cells.count { it is Cell.Virus }

    override fun equals(other: Any?): Boolean = other is Board && cells.contentEquals(other.cells)

    override fun hashCode(): Int = cells.contentHashCode()

    override fun toString(): String = "Board(viruses=${virusCount()})"

    public companion object {
        /** Board width in columns. */
        public const val WIDTH: Int = 8

        /** Board height in rows. */
        public const val HEIGHT: Int = 16

        /** An empty board. */
        public val EMPTY: Board = Board(Array(WIDTH * HEIGHT) { Cell.Empty })

        /** Builds a board from [cells] in row-major order; the size must be [WIDTH] x [HEIGHT]. */
        public fun of(cells: List<Cell>): Board {
            require(cells.size == WIDTH * HEIGHT) { "Expected ${WIDTH * HEIGHT} cells, got ${cells.size}" }
            return Board(cells.toTypedArray())
        }

        /** True if ([row], [col]) lies on the board. */
        public fun inBounds(row: Int, col: Int): Boolean = row in 0 until HEIGHT && col in 0 until WIDTH
    }
}

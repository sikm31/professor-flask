package com.professorflask.client.render

/** Capsule/virus colour. [ordinal] is used as the colour index in packed cells. */
enum class PillColor { RED, YELLOW, BLUE }

/** Side of a capsule half where its partner is attached. */
enum class Link { NONE, LEFT, RIGHT, UP, DOWN }

/**
 * Packed cell: bits 0..1 kind, bits 2..3 colour index, bits 4..6 link. Plain Int, so reading
 * a board in the draw loop allocates nothing.
 */
object RenderCell {
    const val EMPTY = 0
    const val KIND_EMPTY = 0
    const val KIND_VIRUS = 1
    const val KIND_HALF = 2

    private val links = Link.entries.toTypedArray()

    fun virus(color: PillColor): Int = KIND_VIRUS or (color.ordinal shl 2)

    fun half(color: PillColor, link: Link = Link.NONE): Int =
        KIND_HALF or (color.ordinal shl 2) or (link.ordinal shl 4)

    fun kind(cell: Int): Int = cell and 0x3
    fun colorIndex(cell: Int): Int = (cell shr 2) and 0x3
    fun linkOrdinal(cell: Int): Int = (cell shr 4) and 0x7
    fun link(cell: Int): Link = links[linkOrdinal(cell)]
    fun isEmpty(cell: Int): Boolean = kind(cell) == KIND_EMPTY
}

/** Capsule currently falling: two halves at explicit coordinates (row 0 is the top). */
class RenderCapsule(
    val row1: Int,
    val col1: Int,
    val color1: PillColor,
    val row2: Int,
    val col2: Int,
    val color2: PillColor,
)

/** Next capsule shown in the preview (always horizontal: left, right). */
class RenderNext(val left: PillColor, val right: PillColor)

/**
 * Immutable-by-convention snapshot for drawing. [cells] is row-major, size cols*rows, and holds
 * packed [RenderCell] values. Do not mutate after passing it to the UI.
 */
class RenderBoard(
    val cols: Int,
    val rows: Int,
    val cells: IntArray,
    val active: RenderCapsule? = null,
    val next: RenderNext? = null,
) {
    init {
        require(cells.size == cols * rows) { "cells size ${cells.size} != $cols*$rows" }
    }

    fun cell(row: Int, col: Int): Int = cells[row * cols + col]

    companion object {
        const val COLS = 8
        const val ROWS = 16

        fun empty(): RenderBoard = RenderBoard(COLS, ROWS, IntArray(COLS * ROWS))
    }
}

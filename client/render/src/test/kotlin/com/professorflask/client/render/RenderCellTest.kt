package com.professorflask.client.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RenderCellTest {
    @Test
    fun packRoundTrip() {
        for (c in PillColor.entries) for (l in Link.entries) {
            val h = RenderCell.half(c, l)
            assertEquals(RenderCell.KIND_HALF, RenderCell.kind(h))
            assertEquals(c.ordinal, RenderCell.colorIndex(h))
            assertEquals(l, RenderCell.link(h))
        }
        val v = RenderCell.virus(PillColor.BLUE)
        assertEquals(RenderCell.KIND_VIRUS, RenderCell.kind(v))
        assertEquals(PillColor.BLUE.ordinal, RenderCell.colorIndex(v))
    }

    @Test
    fun emptyCell() {
        assertTrue(RenderCell.isEmpty(RenderCell.EMPTY))
    }

    @Test
    fun linkTowardPartner() {
        assertEquals(Link.RIGHT.ordinal, linkToward(0, 3, 0, 4))
        assertEquals(Link.LEFT.ordinal, linkToward(0, 4, 0, 3))
        assertEquals(Link.DOWN.ordinal, linkToward(0, 3, 1, 3))
        assertEquals(Link.UP.ordinal, linkToward(1, 3, 0, 3))
    }

    @Test
    fun boardRejectsWrongSize() {
        assertFailsWith<IllegalArgumentException> { RenderBoard(8, 16, IntArray(5)) }
    }

    @Test
    fun previewBoardsHaveExpectedVirusCounts() {
        fun viruses(b: RenderBoard) = b.cells.count { RenderCell.kind(it) == RenderCell.KIND_VIRUS }
        // Preview halves may overwrite a virus cell, so allow for that.
        assertTrue(viruses(PreviewBoards.forLevel(0)) in 1..4)
        assertTrue(viruses(PreviewBoards.forLevel(20)) in 70..84)
    }
}

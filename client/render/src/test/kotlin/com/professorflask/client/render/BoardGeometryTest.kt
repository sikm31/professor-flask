package com.professorflask.client.render

import kotlin.test.Test
import kotlin.test.assertEquals

class BoardGeometryTest {
    private fun geo(w: Float, h: Float) = BoardGeometry().also { it.update(w, h) }

    @Test
    fun exactFitHasNoMargins() {
        val g = geo(80f, 160f)
        assertEquals(10f, g.cellSize)
        assertEquals(0f, g.originX)
        assertEquals(0f, g.originY)
        assertEquals(0f, g.left(0))
        assertEquals(0f, g.top(0))
        assertEquals(10f, g.right(0))
        assertEquals(10f, g.bottom(0))
        assertEquals(70f, g.left(7))
        assertEquals(150f, g.top(15))
        assertEquals(80f, g.right(7))
        assertEquals(160f, g.bottom(15))
    }

    @Test
    fun heightLimitedCentresHorizontally() {
        val g = geo(200f, 160f)
        assertEquals(10f, g.cellSize)
        assertEquals(60f, g.originX)
        assertEquals(0f, g.originY)
        assertEquals(60f, g.left(0))
        assertEquals(140f, g.right(7))
    }

    @Test
    fun widthLimitedCentresVertically() {
        val g = geo(80f, 200f)
        assertEquals(10f, g.cellSize)
        assertEquals(0f, g.originX)
        assertEquals(20f, g.originY)
        assertEquals(20f, g.top(0))
        assertEquals(180f, g.bottom(15))
    }

    @Test
    fun phonePortraitSize() {
        val g = geo(1080f, 1800f)
        assertEquals(112.5f, g.cellSize)
        assertEquals(1800f, g.boardHeight)
        assertEquals(900f, g.boardWidth)
        assertEquals(90f, g.originX)
    }

    @Test
    fun cellsAreSquareAndAdjacent() {
        val g = geo(333f, 777f)
        for (c in 0 until 7) assertEquals(g.right(c), g.left(c + 1), 1e-3f)
        for (r in 0 until 15) assertEquals(g.bottom(r), g.top(r + 1), 1e-3f)
        assertEquals(g.cellSize, g.right(3) - g.left(3), 1e-3f)
    }

    @Test
    fun degenerateSizeGivesZeroCell() {
        assertEquals(0f, geo(0f, 0f).cellSize)
    }

    @Test
    fun updateIsReusable() {
        val g = geo(80f, 160f)
        g.update(160f, 320f)
        assertEquals(20f, g.cellSize)
    }

    @Test
    fun customGridForPreview() {
        val g = BoardGeometry(2, 1).also { it.update(100f, 50f) }
        assertEquals(50f, g.cellSize)
        assertEquals(50f, g.left(1))
    }
}

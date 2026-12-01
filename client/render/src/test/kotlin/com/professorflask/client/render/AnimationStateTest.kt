package com.professorflask.client.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimationStateTest {
    private val eps = 1e-5f
    private fun cap(row: Int, col: Int) = RenderCapsule(row, col, PillColor.RED, row, col + 1, PillColor.BLUE)

    @Test
    fun clearGhostsLiveExactlyClearTicks() {
        val s = AnimationState()
        s.advance(10, null)
        s.addClearing(15, 2, RenderCell.virus(PillColor.RED), 10)
        assertEquals(1, s.clearCount)
        s.advance(29, null)
        assertEquals(1, s.clearCount)
        s.advance(30, null)
        assertEquals(0, s.clearCount)
    }

    @Test
    fun fallingHalfIsHiddenAtDestinationUntilFallEnds() {
        val s = AnimationState()
        s.addFall(col = 3, fromRow = 13, toRow = 15, cell = RenderCell.half(PillColor.BLUE), tick = 100)
        assertTrue(s.isFalling(15, 3, 100, 0f))
        assertTrue(s.isFalling(15, 3, 107, 0.9f))
        assertFalse(s.isFalling(15, 3, 108, 0f)) // 2 rows * 4 ticks
        assertFalse(s.isFalling(14, 3, 100, 0f))
        s.advance(108, null)
        assertEquals(0, s.fallCount)
    }

    @Test
    fun flashExpiresAfterFlashTicks() {
        val s = AnimationState()
        s.flash(2, 5)
        s.advance(16, null)
        assertEquals(2, s.flashChain)
        s.advance(17, null)
        assertEquals(0, s.flashChain)
    }

    @Test
    fun activeCapsuleSlidesSidewaysOverShiftTicks() {
        val s = AnimationState()
        s.advance(0, cap(2, 3))
        s.advance(10, cap(2, 4))
        s.resolveActive(10, 0f)
        assertEquals(3f, s.shownC1, eps)
        s.resolveActive(11, 0.5f)
        assertEquals(3.5f, s.shownC1, eps)
        s.resolveActive(13, 0f)
        assertEquals(4f, s.shownC1, eps)
        assertEquals(5f, s.shownC2, eps)
        assertEquals(2f, s.shownR1, eps)
    }

    @Test
    fun activeCapsuleStepsDownOverFallTicks() {
        val s = AnimationState()
        s.advance(0, cap(2, 3))
        s.advance(10, cap(3, 3))
        s.resolveActive(12, 0f)
        assertEquals(2.5f, s.shownR1, eps)
        s.resolveActive(14, 0f)
        assertEquals(3f, s.shownR1, eps)
    }

    @Test
    fun retargetContinuesFromShownPositionWithoutJump() {
        val s = AnimationState()
        s.advance(0, cap(2, 3))
        s.advance(10, cap(2, 4))
        s.resolveActive(11, 0f)
        val mid = s.shownC1
        s.advance(11, cap(2, 5))
        s.resolveActive(11, 0f)
        assertEquals(mid, s.shownC1, eps)
    }

    @Test
    fun rotationSnapsInsteadOfSwinging() {
        val s = AnimationState()
        s.advance(0, cap(5, 3))
        s.advance(10, RenderCapsule(5, 3, PillColor.RED, 4, 3, PillColor.BLUE))
        s.resolveActive(10, 0f)
        assertEquals(4f, s.shownR2, eps)
        assertEquals(3f, s.shownC2, eps)
    }

    @Test
    fun newCapsuleAppearsAtItsSpawnPosition() {
        val s = AnimationState()
        s.advance(0, cap(14, 3))
        s.advance(1, null)
        assertFalse(s.hasActive)
        s.advance(50, cap(0, 3))
        s.resolveActive(50, 0f)
        assertEquals(0f, s.shownR1, eps)
    }

    @Test
    fun demoScriptRunsFullLoopAndEndsWithChain() {
        val s = AnimationState()
        val script = DemoScript(s)
        var sawChain = false
        for (t in 0 until DemoScript.LOOP_TICKS) {
            script.step(t)
            if (s.flashChain == 2) sawChain = true
        }
        assertTrue(sawChain)
        // After both clears the bottom row keeps only the yellow virus.
        val board = script.board()
        assertEquals(RenderCell.kind(RenderCell.virus(PillColor.YELLOW)), RenderCell.kind(board.cell(15, 7)))
        assertTrue(RenderCell.isEmpty(board.cell(15, 3)))
    }
}

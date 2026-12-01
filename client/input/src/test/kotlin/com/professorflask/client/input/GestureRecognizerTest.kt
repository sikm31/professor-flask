package com.professorflask.client.input

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GestureRecognizerTest {
    private val slow = 1000L // large dt keeps velocity low

    private fun rec(cfg: GestureConfig = GestureConfig(touchSlopDp = 8f)) = GestureRecognizer(cfg)

    private fun GestureRecognizer.down(x: Float = 100f, y: Float = 100f, t: Long = 0) = onDown(x, y, t, 200f)

    // ---- tap ----

    @Test fun tapIsRotCw() {
        val r = rec(); r.down()
        assertEquals(listOf(InputCommand.ROT_CW), r.onUp(100f, 100f, 100))
    }

    @Test fun tapAt199msIsTapAt200msIsNot() {
        val a = rec(); a.down()
        assertEquals(listOf(InputCommand.ROT_CW), a.onUp(100f, 100f, 199))
        val b = rec(); b.down()
        assertTrue(b.onUp(100f, 100f, 200).isEmpty())
    }

    @Test fun movementJustBelowSlopIsTapAtSlopIsNot() {
        val a = rec(); a.down()
        assertTrue(a.onMove(107.9f, 100f, 50).isEmpty())
        assertEquals(listOf(InputCommand.ROT_CW), a.onUp(107.9f, 100f, 60))
        val b = rec(); b.down()
        b.onMove(108f, 100f, 50)
        assertTrue(b.onUp(108f, 100f, 60).isEmpty())
    }

    @Test fun splitRotateLeftIsCcwRightIsCw() {
        val cfg = GestureConfig(touchSlopDp = 8f, splitRotate = true)
        val l = rec(cfg); l.down(x = 99.9f)
        assertEquals(listOf(InputCommand.ROT_CCW), l.onUp(99.9f, 100f, 50))
        val r = rec(cfg); r.down(x = 100f)
        assertEquals(listOf(InputCommand.ROT_CW), r.onUp(100f, 100f, 50))
    }

    @Test fun leftHalfIsCwWhenSplitDisabled() {
        val r = rec(); r.down(x = 10f)
        assertEquals(listOf(InputCommand.ROT_CW), r.onUp(10f, 100f, 50))
    }

    // ---- horizontal ----

    @Test fun dragBelowColumnEmitsNothingThenOneColumnAt24() {
        val r = rec(); r.down()
        assertTrue(r.onMove(123.9f, 100f, slow).isEmpty())
        assertEquals(listOf(InputCommand.RIGHT), r.onMove(124f, 100f, 2 * slow))
    }

    @Test fun dragLeftAndMultipleColumns() {
        val r = rec(); r.down()
        assertEquals(List(2) { InputCommand.LEFT }, r.onMove(52f, 100f, slow))
        assertEquals(listOf(InputCommand.LEFT), r.onMove(27f, 100f, 2 * slow))
    }

    @Test fun draggingBackEmitsOpposite() {
        val r = rec(); r.down()
        r.onMove(124f, 100f, slow)
        assertEquals(listOf(InputCommand.LEFT), r.onMove(99f, 100f, 2 * slow))
    }

    @Test fun columnStepFromConfigAndClamped() {
        val a = rec(GestureConfig(touchSlopDp = 8f, columnDp = 16f)); a.down()
        assertEquals(listOf(InputCommand.RIGHT), a.onMove(116f, 100f, slow))
        val b = rec(GestureConfig(touchSlopDp = 8f, columnDp = 5f)); b.down() // clamped to 16
        assertTrue(b.onMove(115f, 100f, slow).isEmpty())
        val c = rec(GestureConfig(touchSlopDp = 8f, columnDp = 100f)); c.down() // clamped to 40
        assertTrue(c.onMove(139f, 100f, slow).isEmpty())
        assertEquals(listOf(InputCommand.RIGHT), c.onMove(140f, 100f, 2 * slow))
    }

    @Test fun axisLockedHorizontalIgnoresLaterVerticalMovement() {
        val r = rec(); r.down()
        r.onMove(110f, 100f, slow) // locks horizontal
        assertTrue(r.onMove(110f, 200f, 2 * slow).isEmpty())
    }

    @Test fun diagonalTieLocksHorizontal() {
        val r = rec(); r.down()
        r.onMove(110f, 110f, slow)
        assertTrue(r.onMove(110f, 200f, 2 * slow).isEmpty())
    }

    // ---- vertical / soft ----

    @Test fun softEveryStep() {
        val r = rec(); r.down()
        assertTrue(r.onMove(100f, 123.9f, slow).isEmpty())
        assertEquals(listOf(InputCommand.SOFT), r.onMove(100f, 124f, 2 * slow))
        assertTrue(r.onMove(100f, 147f, 3 * slow).isEmpty())
        assertEquals(listOf(InputCommand.SOFT), r.onMove(100f, 148f, 4 * slow))
    }

    @Test fun upwardDragDoesNothing() {
        val r = rec(); r.down()
        assertTrue(r.onMove(100f, 20f, slow).isEmpty())
        assertTrue(r.onUp(100f, 20f, 2 * slow).isEmpty())
    }

    @Test fun axisLockedVerticalIgnoresHorizontal() {
        val r = rec(); r.down()
        r.onMove(100f, 110f, slow)
        assertTrue(r.onMove(200f, 110f, 2 * slow).isEmpty())
    }

    @Test fun slowLongDragNeverHard() {
        val r = rec(); r.down()
        val out = (1..20).flatMap { r.onMove(100f, 100f + it * 10f, it * 100L) } // 100 dp/s
        assertTrue(out.isNotEmpty() && out.all { it == InputCommand.SOFT })
        assertFalse(r.isBlocked)
    }

    // ---- flick ----

    @Test fun flickAboveThresholdIsHard() {
        val r = rec(); r.down()
        // 60 dp in 30 ms = 2000 dp/s
        assertEquals(listOf(InputCommand.HARD), r.onMove(100f, 160f, 30))
        assertTrue(r.isBlocked)
    }

    @Test fun flickVelocityExactlyThresholdIsNotHard() {
        val r = rec(); r.down()
        // 60 dp in 40 ms = 1500 dp/s exactly -> not strictly greater
        assertEquals(listOf(InputCommand.SOFT, InputCommand.SOFT), r.onMove(100f, 160f, 40))
        assertFalse(r.isBlocked)
    }

    @Test fun flickJustAboveThresholdIsHard() {
        val r = rec(); r.down()
        assertEquals(listOf(InputCommand.HARD), r.onMove(100f, 160f, 39))
    }

    @Test fun flickDistanceBoundary() {
        val a = rec(); a.down()
        // 47.9 dp in 10 ms: fast but too short -> one SOFT
        assertEquals(listOf(InputCommand.SOFT), a.onMove(100f, 147.9f, 10))
        val b = rec(); b.down()
        assertEquals(listOf(InputCommand.HARD), b.onMove(100f, 148f, 10))
    }

    @Test fun flickDetectedOverSeveralEvents() {
        val r = rec(); r.down()
        assertTrue(r.onMove(100f, 110f, 8).isEmpty())
        assertTrue(r.onMove(100f, 130f, 16).all { it == InputCommand.SOFT })
        assertEquals(listOf(InputCommand.HARD), r.onMove(100f, 160f, 24))
    }

    @Test fun slowStartThenFastFinishUsesRecentWindow() {
        val r = rec(); r.down()
        r.onMove(100f, 120f, 1000)
        r.onMove(100f, 125f, 2000)
        // last 100 ms: 125 -> 190 in 20 ms
        assertEquals(listOf(InputCommand.HARD), r.onMove(100f, 190f, 2020))
    }

    @Test fun fastUpwardOrHorizontalFlickIsNotHard() {
        val r = rec(); r.down()
        assertTrue(r.onMove(100f, 0f, 10).isEmpty())
        val h = rec(); h.down()
        assertEquals(List(5) { InputCommand.RIGHT }, h.onMove(230f, 100f, 10))
    }

    @Test fun hardOnUpEvent() {
        val r = rec(); r.down()
        r.onMove(100f, 110f, 10)
        assertEquals(listOf(InputCommand.HARD), r.onUp(100f, 170f, 30))
    }

    // ---- block after HARD ----

    @Test fun inputBlockedAfterHardUntilSpawn() {
        val r = rec(); r.down()
        r.onMove(100f, 160f, 30)
        assertTrue(r.onMove(100f, 300f, 40).isEmpty()) // rest of the same gesture
        assertTrue(r.onUp(100f, 300f, 50).isEmpty())

        r.down(t = 1000) // tap blocked
        assertTrue(r.onUp(100f, 100f, 1050).isEmpty())
        r.down(t = 2000) // drag blocked
        assertTrue(r.onMove(160f, 100f, 2100).isEmpty())
        r.onUp(160f, 100f, 2200)
        r.down(t = 3000) // soft blocked
        assertTrue(r.onMove(100f, 150f, 4000).isEmpty())
        r.onUp(100f, 150f, 4100)
        r.down(t = 5000) // second flick blocked
        assertTrue(r.onMove(100f, 200f, 5010).isEmpty())
        r.onUp(100f, 200f, 5020)

        r.onSpawn()
        assertFalse(r.isBlocked)
        r.down(t = 6000)
        assertEquals(listOf(InputCommand.ROT_CW), r.onUp(100f, 100f, 6050))
    }

    @Test fun cancelEndsGestureWithoutCommands() {
        val r = rec(); r.down()
        r.onCancel()
        assertTrue(r.onUp(100f, 100f, 50).isEmpty())
        assertTrue(r.onMove(200f, 100f, 60).isEmpty())
    }

    @Test fun newGestureResetsState() {
        val r = rec(); r.down()
        r.onMove(148f, 100f, slow)
        r.onUp(148f, 100f, 2 * slow)
        r.down(t = 5000)
        assertEquals(listOf(InputCommand.RIGHT), r.onMove(124f, 100f, 6000))
    }
}

package com.professorflask.client.input

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ButtonRepeaterTest {
    private val L = InputCommand.LEFT
    private val R = InputCommand.RIGHT

    /** Ticks [n] times, returns 1-based tick numbers where [cmd] fired. */
    private fun ButtonRepeater.fires(n: Int, cmd: InputCommand): List<Int> =
        (1..n).filter { cmd in tick() }

    @Test fun firstFireOnPress() {
        assertEquals(listOf(L), ButtonRepeater().press(L))
    }

    @Test fun dasThenArr() {
        val r = ButtonRepeater(); r.press(L)
        assertEquals(listOf(10, 14, 18, 22), r.fires(22, L))
    }

    @Test fun noRepeatBeforeDas() {
        val r = ButtonRepeater(); r.press(R)
        assertEquals(emptyList(), r.fires(9, R))
    }

    @Test fun releaseStopsAndNewPressRestartsDas() {
        val r = ButtonRepeater(); r.press(L)
        r.fires(12, L); r.release(L)
        assertEquals(emptyList(), r.fires(20, L))
        assertEquals(listOf(L), r.press(L))
        assertEquals(listOf(10), r.fires(10, L))
    }

    @Test fun osKeyRepeatIgnored() {
        val r = ButtonRepeater(); r.press(L)
        assertTrue(r.press(L).isEmpty())
        assertEquals(listOf(10), r.fires(10, L))
    }

    @Test fun directionChangeFiresImmediatelyAndRestartsDas() {
        val r = ButtonRepeater(); r.press(L); r.fires(12, L)
        assertEquals(listOf(R), r.press(R))
        assertEquals(emptyList(), r.fires(9, L))
        assertEquals(listOf(1, 5), r.fires(5, R)) // 9 ticks already elapsed since press
    }

    @Test fun releasingNewerResumesOlderWithFreshDas() {
        val r = ButtonRepeater(); r.press(L); r.press(R)
        r.fires(5, R); r.release(R)
        assertEquals(listOf(10), r.fires(10, L))
    }

    @Test fun releasingOlderKeepsNewerRepeating() {
        val r = ButtonRepeater(); r.press(L); r.fires(3, L); r.press(R)
        r.release(L)
        assertEquals(listOf(10, 14), r.fires(14, R))
    }

    @Test fun softRepeatsEvery4Ticks() {
        val r = ButtonRepeater()
        assertEquals(listOf(InputCommand.SOFT), r.press(InputCommand.SOFT))
        assertEquals(listOf(4, 8, 12), r.fires(12, InputCommand.SOFT))
        r.release(InputCommand.SOFT)
        assertEquals(emptyList(), r.fires(10, InputCommand.SOFT))
    }

    @Test fun softAndDirectionIndependent() {
        val r = ButtonRepeater(); r.press(L); r.press(InputCommand.SOFT)
        val ticks = (1..10).map { r.tick() }
        assertEquals(listOf(InputCommand.SOFT), ticks[3])
        assertEquals(2, ticks.count { InputCommand.SOFT in it })
        assertEquals(listOf(L), ticks[9])
    }

    @Test fun rotateAndHardNeverRepeat() {
        val r = ButtonRepeater()
        for (c in listOf(InputCommand.ROT_CW, InputCommand.ROT_CCW, InputCommand.HARD)) {
            assertEquals(listOf(c), r.press(c))
        }
        assertEquals(emptyList(), r.fires(60, InputCommand.ROT_CW))
        assertTrue((1..60).all { r.tick().isEmpty() })
    }

    @Test fun releaseAllStopsEverything() {
        val r = ButtonRepeater(); r.press(L); r.press(InputCommand.SOFT)
        r.releaseAll()
        assertTrue((1..30).all { r.tick().isEmpty() })
    }

    @Test fun customConfig() {
        val r = ButtonRepeater(RepeatConfig(dasTicks = 3, arrTicks = 2)); r.press(L)
        assertEquals(listOf(3, 5, 7), r.fires(7, L))
    }
}

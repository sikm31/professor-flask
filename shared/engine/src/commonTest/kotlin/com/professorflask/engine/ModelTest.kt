package com.professorflask.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class EngineConfigTest {
    @Test
    fun intervalInvariants() {
        for (s in Speed.entries) {
            assertTrue(EngineConfig.minInterval(s) in 1..EngineConfig.initialInterval(s))
            assertTrue(EngineConfig.minInterval(s) > EngineConfig.SUDDEN_DEATH_MIN_INTERVAL)
        }
        assertTrue(EngineConfig.initialInterval(Speed.LOW) > EngineConfig.initialInterval(Speed.MED))
        assertTrue(EngineConfig.initialInterval(Speed.MED) > EngineConfig.initialInterval(Speed.HI))
        assertTrue(EngineConfig.minInterval(Speed.LOW) > EngineConfig.minInterval(Speed.MED))
        assertTrue(EngineConfig.minInterval(Speed.MED) > EngineConfig.minInterval(Speed.HI))
    }

    @Test
    fun decisionValues() {
        assertEquals(40, EngineConfig.initialInterval(Speed.LOW))
        assertEquals(25, EngineConfig.initialInterval(Speed.MED))
        assertEquals(15, EngineConfig.initialInterval(Speed.HI))
        assertEquals(6, EngineConfig.minInterval(Speed.LOW))
        assertEquals(5, EngineConfig.minInterval(Speed.MED))
        assertEquals(4, EngineConfig.minInterval(Speed.HI))
        assertEquals(10, EngineConfig.CAPSULES_PER_SPEEDUP)
        assertEquals(15, EngineConfig.LOCK_DELAY)
        assertEquals(5, EngineConfig.MAX_LOCK_RESETS)
        assertEquals(20, EngineConfig.CLEAR_TICKS)
        assertEquals(4, EngineConfig.FALL_TICKS_PER_ROW)
        assertEquals(10, EngineConfig.SPAWN_DELAY)
        assertEquals(60, EngineConfig.TICKS_PER_SECOND)
        assertEquals(3 * 60 * EngineConfig.TICKS_PER_SECOND, EngineConfig.SUDDEN_DEATH_START_TICK)
        assertEquals(2, EngineConfig.SUDDEN_DEATH_DIVISOR)
        assertEquals(5, EngineConfig.SUDDEN_DEATH_CAPSULES_PER_SPEEDUP)
        assertEquals(9, EngineConfig.BAG_SIZE)
    }

    @Test
    fun spawnCellsFitOnBoard() {
        assertTrue(Board.inBounds(EngineConfig.SPAWN_ROW, EngineConfig.SPAWN_COL))
        assertTrue(Board.inBounds(EngineConfig.SPAWN_ROW, EngineConfig.SPAWN_COL + 1))
    }

    @Test
    fun hashIntervalIsOneSecond() {
        assertEquals(EngineConfig.TICKS_PER_SECOND, EngineConfig.HASH_INTERVAL_TICKS)
    }
}

class BoardTest {
    @Test
    fun emptyBoardHasExpectedShape() {
        assertEquals(8, Board.WIDTH)
        assertEquals(16, Board.HEIGHT)
        assertEquals(128, Board.EMPTY.toList().size)
        assertEquals(0, Board.EMPTY.virusCount())
        assertEquals(Cell.Empty, Board.EMPTY[15, 7])
    }

    @Test
    fun withIsImmutable() {
        val b = Board.EMPTY.with(15, 0, Cell.Virus(CapsuleColor.RED))
        assertEquals(Cell.Virus(CapsuleColor.RED), b[Position(15, 0)])
        assertEquals(Cell.Empty, Board.EMPTY[15, 0])
        assertEquals(1, b.virusCount())
        assertNotEquals(Board.EMPTY, b)
        assertEquals(b, Board.of(b.toList()))
        assertEquals(b.hashCode(), Board.of(b.toList()).hashCode())
    }

    @Test
    fun boundsAreChecked() {
        assertFailsWith<IndexOutOfBoundsException> { Board.EMPTY[16, 0] }
        assertFailsWith<IndexOutOfBoundsException> { Board.EMPTY[0, -1] }
        assertFailsWith<IndexOutOfBoundsException> { Board.EMPTY.with(0, 8, Cell.Empty) }
        assertFailsWith<IllegalArgumentException> { Board.of(emptyList()) }
    }
}

class CapsuleTest {
    private val pair = CapsulePair(CapsuleColor.RED, CapsuleColor.BLUE)

    private fun capsule(r: Rotation) = ActiveCapsule(10, 3, r, pair, 0, EngineConfig.LOCK_DELAY, 0)

    @Test
    fun halvesFollowRotationCycle() {
        val r = CapsuleColor.RED
        val b = CapsuleColor.BLUE
        assertEquals(
            listOf(CapsuleHalf(Position(10, 3), r, Link.RIGHT), CapsuleHalf(Position(10, 4), b, Link.LEFT)),
            capsule(Rotation.HORIZONTAL_AB).halves(),
        )
        assertEquals(
            listOf(CapsuleHalf(Position(9, 3), r, Link.DOWN), CapsuleHalf(Position(10, 3), b, Link.UP)),
            capsule(Rotation.VERTICAL_AB).halves(),
        )
        assertEquals(
            listOf(CapsuleHalf(Position(10, 3), b, Link.RIGHT), CapsuleHalf(Position(10, 4), r, Link.LEFT)),
            capsule(Rotation.HORIZONTAL_BA).halves(),
        )
        assertEquals(
            listOf(CapsuleHalf(Position(9, 3), b, Link.DOWN), CapsuleHalf(Position(10, 3), r, Link.UP)),
            capsule(Rotation.VERTICAL_BA).halves(),
        )
    }
}

package com.professorflask.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LevelTableTest {
    @Test
    fun virusCountFollowsFormula() {
        for (l in 0..20) assertEquals(minOf(4 * (l + 1), 84), LevelTable.virusCount(l))
        assertEquals(4, LevelTable.virusCount(0))
        assertEquals(84, LevelTable.virusCount(20))
    }

    @Test
    fun speedByLevel() {
        for (l in 0..6) assertEquals(Speed.LOW, LevelTable.speed(l))
        for (l in 7..13) assertEquals(Speed.MED, LevelTable.speed(l))
        for (l in 14..20) assertEquals(Speed.HI, LevelTable.speed(l))
    }

    @Test
    fun zoneByLevel() {
        for (l in 0..14) assertEquals(VirusZone(6, 15), LevelTable.zone(l))
        for (l in 15..16) assertEquals(VirusZone(5, 15), LevelTable.zone(l))
        for (l in 17..18) assertEquals(VirusZone(4, 15), LevelTable.zone(l))
        for (l in 19..20) assertEquals(VirusZone(3, 15), LevelTable.zone(l))
    }

    @Test
    fun zoneHasRoomForViruses() {
        for (l in 0..20) {
            val z = LevelTable.zone(l)
            assertTrue(z.rows * Board.WIDTH > LevelTable.virusCount(l), "level $l: no room")
            assertTrue(15 in z)
            assertTrue(2 !in z)
        }
    }

    @Test
    fun rejectsOutOfRangeLevel() {
        assertFailsWith<IllegalArgumentException> { LevelTable.speed(-1) }
        assertFailsWith<IllegalArgumentException> { LevelTable.virusCount(21) }
        assertFailsWith<IllegalArgumentException> { LevelTable.zone(21) }
        assertFailsWith<IllegalArgumentException> { VirusZone(5, 16) }
    }

    @Test
    fun zoneRows() {
        assertEquals(10, VirusZone(6, 15).rows)
    }
}

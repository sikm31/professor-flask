package com.professorflask.rng

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RngModuleTest {
    @Test
    fun splitMix64ReferenceVectorsSeed0() {
        val r = Rng(0L)
        assertEquals(0xE220A8397B1DCDAFuL.toLong(), r.nextLong())
        assertEquals(0x6E789E6AA1B965F4uL.toLong(), r.nextLong())
        assertEquals(0x06C45D188009454FuL.toLong(), r.nextLong())
        assertEquals(0xF88BB8A8724C81ECuL.toLong(), r.nextLong())
    }

    @Test
    fun nextIntKnownVectors() {
        val r = Rng(12345L)
        val actual = IntArray(10) { r.nextInt(100) }
        assertContentEquals(EXPECTED_NEXT_INT, actual)
    }

    @Test
    fun matchStreamsKnownVectors() {
        val m = MatchRng(42L)
        assertEquals(EXPECTED_VIRUSES, List(2) { m.viruses.nextLong() })
        assertEquals(EXPECTED_CAPSULES, List(2) { m.capsules.nextLong() })
        assertEquals(EXPECTED_GARBAGE, List(2) { m.garbage.nextLong() })
    }

    @Test
    fun streamsAreIndependent() {
        val a = MatchRng(7L)
        val b = MatchRng(7L)
        repeat(1000) { a.viruses.nextLong() }
        repeat(500) { a.garbage.nextInt(8) }
        assertEquals(b.capsules.nextLong(), a.capsules.nextLong())
        val c = MatchRng(7L)
        repeat(1000) { c.viruses.nextLong() }
        assertEquals(c.viruses.nextLong(), a.viruses.nextLong())
    }

    @Test
    fun streamsDifferFromEachOther() {
        val m = MatchRng(1L)
        val firsts = RngStream.entries.map { m[it].nextLong() }
        assertEquals(3, firsts.toSet().size)
        assertSame(m.viruses, m[RngStream.VIRUSES])
        assertSame(m.capsules, m[RngStream.CAPSULES])
        assertSame(m.garbage, m[RngStream.GARBAGE])
    }

    @Test
    fun differentSeedsDifferentSequences() {
        assertNotEquals(MatchRng(1L).viruses.nextLong(), MatchRng(2L).viruses.nextLong())
    }

    @Test
    fun restoreContinuesSequence() {
        val r = Rng(99L)
        repeat(17) { r.nextLong() }
        val snap = r.snapshot()
        val expected = List(20) { r.nextInt(1000) }
        r.restore(snap)
        assertEquals(expected, List(20) { r.nextInt(1000) })
        val other = Rng.fromSnapshot(snap)
        assertEquals(expected, List(20) { other.nextInt(1000) })
    }

    @Test
    fun matchSnapshotRestore() {
        val m = MatchRng(5L)
        repeat(10) {
            m.viruses.nextLong()
            m.capsules.nextLong()
            m.garbage.nextLong()
        }
        val snap = m.snapshot()
        val expected = RngStream.entries.map { m[it].nextLong() }
        val copy = MatchRng.fromSnapshot(snap)
        assertEquals(expected, RngStream.entries.map { copy[it].nextLong() })
        m.restore(snap)
        assertEquals(expected, RngStream.entries.map { m[it].nextLong() })
    }

    @Test
    fun nextIntInRange() {
        val r = Rng(3L)
        for (bound in listOf(1, 2, 3, 7, 8, 9, 16, 84, 1000, 1 shl 30, Int.MAX_VALUE)) {
            repeat(2000) {
                val v = r.nextInt(bound)
                assertTrue(v in 0 until bound, "bound=$bound v=$v")
            }
        }
        assertEquals(0, r.nextInt(1))
    }

    @Test
    fun nextIntRoughlyUniform() {
        val r = Rng(2024L)
        val counts = IntArray(6)
        repeat(60000) { counts[r.nextInt(6)]++ }
        counts.forEach { assertTrue(it in 9500..10500, "counts=${counts.toList()}") }
    }

    @Test
    fun nextIntRejectsNonPositiveBound() {
        assertFailsWith<IllegalArgumentException> { Rng(1L).nextInt(0) }
        assertFailsWith<IllegalArgumentException> { Rng(1L).nextInt(-5) }
    }

    @Test
    fun shuffleIsDeterministicPermutation() {
        val a = MutableList(9) { it }
        val b = MutableList(9) { it }
        Rng(8L).shuffle(a)
        Rng(8L).shuffle(b)
        assertEquals(a, b)
        assertEquals((0 until 9).toList(), a.sorted())
        assertEquals(EXPECTED_SHUFFLE, a)
    }

    private companion object {
        val EXPECTED_NEXT_INT = intArrayOf(12, 70, 42, 11, 74, 73, 26, 32, 44, 46)
        val EXPECTED_VIRUSES = listOf(-3185148140599455977L, -1037744936283441426L)
        val EXPECTED_CAPSULES = listOf(-5214826299275921812L, -7839631534946151623L)
        val EXPECTED_GARBAGE = listOf(5699456010799681999L, 6673030119800752617L)
        val EXPECTED_SHUFFLE = listOf(7, 5, 4, 6, 1, 3, 8, 2, 0)
    }
}

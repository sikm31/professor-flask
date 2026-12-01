package com.professorflask.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GoldenFileTest {
    private val sample = GoldenFile.record(
        Replay(
            EngineConfig.ENGINE_VERSION, -5L, 3, Speed.HI,
            listOf(TickInput(0, Action.LEFT), TickInput(0, Action.SOFT), TickInput(70, Action.HARD)),
            200,
        ),
    )

    @Test
    fun aFormattedGoldenFileParsesBackToTheSameData() {
        assertEquals(sample, GoldenFile.parse(sample.format("comment")))
    }

    @Test
    fun commentsAndBlankLinesAreIgnored() {
        val text = sample.format().replace("seed", "\n# note\nseed")
        assertEquals(sample, GoldenFile.parse(text))
    }

    @Test
    fun aFileWithoutTheMagicLineIsRejected() {
        assertFailsWith<IllegalArgumentException> { GoldenFile.parse("engine 1\n") }
    }

    @Test
    fun anUnknownActionIsRejected() {
        assertFailsWith<IllegalArgumentException> { GoldenFile.parse(sample.format().replace("HARD", "JUMP")) }
    }

    @Test
    fun aFileWithoutReferenceSectionsIsRejected() {
        val header = sample.format().lines().takeWhile { !it.startsWith("hash") }.joinToString("\n")
        assertFailsWith<IllegalArgumentException> { GoldenFile.parse(header) }
    }

    @Test
    fun hashLinesOutOfSequenceAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            GoldenFile.parse(sample.format().replace("hash 60 ", "hash 61 "))
        }
    }

    @Test
    fun aHashIsWrittenAsSixteenHexDigits() {
        assertEquals("00000000000000ff", GoldenFile.hex(255L))
        assertEquals("ffffffffffffffff", GoldenFile.hex(-1L))
    }
}

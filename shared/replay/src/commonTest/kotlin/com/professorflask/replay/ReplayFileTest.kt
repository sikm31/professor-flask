package com.professorflask.replay

import com.professorflask.engine.Action
import com.professorflask.engine.Replay
import com.professorflask.engine.Speed
import com.professorflask.engine.TickInput
import com.professorflask.rng.Rng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReplayFileTest {
    private val sample = Replay(
        engineVersion = 1,
        seed = 42L,
        level = 3,
        speed = Speed.MED,
        inputs = listOf(
            TickInput(0, Action.LEFT),
            TickInput(0, Action.ROT_CW),
            TickInput(5, Action.HARD),
        ),
        endTick = 100,
    )

    private val sampleBody = "PFREPLAY 1\nengine 1\nseed 42\nlevel 3\nspeed MED\nend 100\n" +
        "0 LEFT\n0 ROT_CW\n5 HARD\n"

    /** Fixed example file; the checksum was computed independently (python, FNV-1a 64). */
    private val fixedFile = sampleBody + "checksum 02cb217fe81718d8\n"

    /** Appends a correct checksum to an arbitrary body so tests can reach the semantic checks. */
    private fun sealed(body: String): String {
        var h = -3750763034362895579L
        for (b in body.encodeToByteArray()) h = (h xor (b.toLong() and 0xFF)) * 1099511628211L
        return body + "checksum " + h.toULong().toString(16).padStart(16, '0') + "\n"
    }

    private fun fails(text: String, fragment: String) {
        val e = assertFailsWith<IllegalArgumentException> { ReplayFile.decode(text) }
        assertTrue(e.message!!.contains(fragment), "message '${e.message}' should contain '$fragment'")
    }

    @Test
    fun fixedFileDecodesAndEncodesBack() {
        assertEquals(sample, ReplayFile.decode(fixedFile))
        assertEquals(fixedFile, ReplayFile.encode(sample))
        assertEquals(fixedFile, sealed(sampleBody))
    }

    @Test
    fun emptyInputsAndExtremeSeedRoundTrip() {
        val r = Replay(1, Long.MIN_VALUE, 0, Speed.LOW, emptyList(), 0)
        assertEquals(r, ReplayFile.decode(ReplayFile.encode(r)))
    }

    @Test
    fun randomReplaysRoundTrip() {
        val rng = Rng(12345L)
        repeat(200) {
            val end = 1 + rng.nextInt(5000)
            val ticks = IntArray(rng.nextInt(300)) { rng.nextInt(end) }
            ticks.sort()
            val inputs = ticks.map { TickInput(it, Action.entries[rng.nextInt(Action.entries.size)]) }
            val r = Replay(rng.nextInt(1000), rng.nextLong(), rng.nextInt(21), Speed.entries[rng.nextInt(3)], inputs, end)
            val text = ReplayFile.encode(r)
            assertEquals(r, ReplayFile.decode(text))
            assertEquals(text, ReplayFile.encode(ReplayFile.decode(text)))
        }
    }

    @Test
    fun corruptedContentIsRejected() {
        fails(fixedFile.replace("seed 42", "seed 43"), "checksum mismatch")
        fails(fixedFile.replace("5 HARD", "6 HARD"), "checksum mismatch")
    }

    @Test
    fun malformedChecksumIsRejected() {
        fails(sampleBody + "checksum 123\n", "16 lowercase hex")
        fails(sampleBody + "checksum ABCDEF0123456789\n", "16 lowercase hex")
        fails(sampleBody + "sum 0000000000000000\n", "expected 'checksum")
    }

    @Test
    fun truncatedOrUnterminatedIsRejected() {
        fails("", "newline")
        fails(fixedFile.dropLast(1), "newline")
        fails("PFREPLAY 1\nengine 1\n", "truncated")
    }

    @Test
    fun unknownVersionIsRejected() {
        fails(sealed(sampleBody.replace("PFREPLAY 1", "PFREPLAY 2")), "unsupported format version 2")
        fails(sealed(sampleBody.replace("PFREPLAY 1", "PFREPLAY")), "Line 1")
        fails(sealed(sampleBody.replace("PFREPLAY 1", "REPLAY 1")), "Line 1")
    }

    @Test
    fun unknownActionIsRejectedWithLineNumber() {
        fails(sealed(sampleBody.replace("5 HARD", "5 JUMP")), "Line 9: unknown action 'JUMP'")
    }

    @Test
    fun unknownSpeedIsRejected() {
        fails(sealed(sampleBody.replace("MED", "FAST")), "Line 5: unknown speed")
    }

    @Test
    fun tickOrderViolationsAreRejected() {
        fails(sealed(sampleBody.replace("5 HARD", "-1 HARD")), "Line 9")
        fails(sealed(sampleBody.replace("0 ROT_CW", "7 ROT_CW")), "Line 9: tick 5 is lower")
        fails(sealed(sampleBody.replace("5 HARD", "100 HARD")), "not before end")
    }

    @Test
    fun nonCanonicalFormattingIsRejected() {
        fails(sealed(sampleBody.replace("seed 42", "seed +42")), "Line 3")
        fails(sealed(sampleBody.replace("level 3", "level 03")), "Line 4")
        fails(sealed(sampleBody.replace("level 3", "level x")), "Line 4")
        fails(sealed(sampleBody.replace("engine 1", "engine  1")), "Line 2")
        fails(sealed(sampleBody.replace("0 LEFT", "0  LEFT")), "Line 7")
        fails(sealed(sampleBody.replace("0 LEFT\n", "\n")), "Line 7")
        fails(sealed(sampleBody.replace("end 100", "end -5")), "Line 6")
        fails(sealed(sampleBody.replace("\n", "\r\n")), "Line 1")
    }
}

package com.professorflask.engine

import com.professorflask.rng.MatchRngSnapshot
import com.professorflask.rng.RngSnapshot
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class StateCodecTest {
    private fun sample(): EngineState {
        var board = Board.EMPTY
            .with(15, 0, Cell.Virus(CapsuleColor.RED))
            .with(14, 3, Cell.Half(CapsuleColor.YELLOW, Link.RIGHT))
            .with(14, 4, Cell.Half(CapsuleColor.BLUE, Link.LEFT))
            .with(10, 7, Cell.Half(CapsuleColor.BLUE, Link.NONE))
        board = board.with(13, 2, Cell.Virus(CapsuleColor.BLUE))
        return EngineState(
            tick = 123,
            board = board,
            capsule = ActiveCapsule(2, 3, Rotation.VERTICAL_AB, CapsulePair(CapsuleColor.RED, CapsuleColor.BLUE), 7, 11, 2),
            bag = List(EngineConfig.BAG_SIZE) { CapsulePair(CapsuleColor.entries[it / 3], CapsuleColor.entries[it % 3]) },
            bagIndex = 4,
            next = CapsulePair(CapsuleColor.YELLOW, CapsuleColor.YELLOW),
            phase = Phase.CONTROL,
            phaseTimer = 0,
            chain = 0,
            clearing = emptyList(),
            rng = MatchRngSnapshot(RngSnapshot(1L), RngSnapshot(-2L), RngSnapshot(0x1234_5678_9ABC_DEF0L)),
            gravityInterval = 25,
            capsulesUntilSpeedup = 6,
            result = GameResult.InProgress,
            stats = MatchStats(123, 1, 5, 2, 0, 0),
        )
    }

    private fun hash(s: EngineState) = StateCodec.hash(s)

    @Test
    fun fnvKnownVectors() {
        assertEquals(-0x340d631b7bdddcdbL, StateCodec.fnv1a64(ByteArray(0)))
        assertEquals(0xaf63dc4c8601ec8cUL.toLong(), StateCodec.fnv1a64("a".encodeToByteArray()))
        assertEquals(0x85944171f73967e8UL.toLong(), StateCodec.fnv1a64("foobar".encodeToByteArray()))
        assertEquals(0xdcb27518fed9d577UL.toLong(), StateCodec.fnv1a64("foo".encodeToByteArray()))
    }

    @Test
    fun encodingIsBigEndianAndStable() {
        val bytes = StateCodec.encode(sample())
        assertEquals(StateCodec.FORMAT_VERSION, bytes[0].toInt())
        assertContentEquals(byteArrayOf(0, 0, 0, 123), bytes.copyOfRange(1, 5))
        assertEquals(hash(sample()), hash(sample()))
    }

    @Test
    fun roundTrip() {
        val s = sample()
        assertEquals(s, StateCodec.decode(StateCodec.encode(s)))
        val clearing = s.copy(
            capsule = null,
            phase = Phase.CLEARING,
            phaseTimer = 9,
            chain = 2,
            clearing = listOf(Position(14, 3), Position(14, 4)),
            result = GameResult.Won,
        )
        assertEquals(clearing, StateCodec.decode(StateCodec.encode(clearing)))
        val lost = s.copy(result = GameResult.Lost, phase = Phase.ENDED)
        assertEquals(lost, StateCodec.decode(StateCodec.encode(lost)))
    }

    @Test
    fun extensionFunctionMatchesCodec() {
        assertEquals(hash(sample()), sample().stateHash())
    }

    @Test
    fun everyFieldChangesHash() {
        val s = sample()
        val base = hash(s)
        val capsule = s.capsule!!
        val variants = mapOf(
            "tick" to s.copy(tick = 124),
            "board cell" to s.copy(board = s.board.with(0, 0, Cell.Virus(CapsuleColor.RED))),
            "board colour" to s.copy(board = s.board.with(15, 0, Cell.Virus(CapsuleColor.BLUE))),
            "board link" to s.copy(board = s.board.with(14, 3, Cell.Half(CapsuleColor.YELLOW, Link.NONE))),
            "board kind" to s.copy(board = s.board.with(15, 0, Cell.Half(CapsuleColor.RED, Link.NONE))),
            "capsule absent" to s.copy(capsule = null),
            "capsule row" to s.copy(capsule = capsule.copy(row = 3)),
            "capsule col" to s.copy(capsule = capsule.copy(col = 4)),
            "capsule rotation" to s.copy(capsule = capsule.copy(rotation = Rotation.HORIZONTAL_AB)),
            "capsule colours" to s.copy(capsule = capsule.copy(colors = CapsulePair(CapsuleColor.BLUE, CapsuleColor.RED))),
            "capsule gravity" to s.copy(capsule = capsule.copy(gravityCounter = 8)),
            "capsule lock timer" to s.copy(capsule = capsule.copy(lockTimer = 12)),
            "capsule lock resets" to s.copy(capsule = capsule.copy(lockResets = 3)),
            "phase" to s.copy(phase = Phase.FALLING),
            "phase timer" to s.copy(phaseTimer = 1),
            "chain" to s.copy(chain = 1),
            "clearing" to s.copy(clearing = listOf(Position(1, 1))),
            "rng viruses" to s.copy(rng = s.rng.copy(viruses = RngSnapshot(5L))),
            "rng capsules" to s.copy(rng = s.rng.copy(capsules = RngSnapshot(5L))),
            "rng garbage" to s.copy(rng = s.rng.copy(garbage = RngSnapshot(5L))),
            "bag content" to s.copy(bag = s.bag.reversed()),
            "bag index" to s.copy(bagIndex = 5),
            "next" to s.copy(next = CapsulePair(CapsuleColor.RED, CapsuleColor.YELLOW)),
            "gravity interval" to s.copy(gravityInterval = 24),
            "speedup counter" to s.copy(capsulesUntilSpeedup = 5),
            "result won" to s.copy(result = GameResult.Won),
            "result lost" to s.copy(result = GameResult.Lost),
            "stats ticks" to s.copy(stats = s.stats.copy(ticks = 1)),
            "stats viruses" to s.copy(stats = s.stats.copy(virusesCleared = 2)),
            "stats capsules" to s.copy(stats = s.stats.copy(capsulesUsed = 6)),
            "stats chain" to s.copy(stats = s.stats.copy(maxChain = 3)),
            "stats sent" to s.copy(stats = s.stats.copy(garbageSent = 1)),
            "stats received" to s.copy(stats = s.stats.copy(garbageReceived = 1)),
        )
        val seen = HashSet<Long>()
        for ((name, v) in variants) {
            assertNotEquals(base, hash(v), "hash must change: $name")
            seen.add(hash(v))
        }
        assertEquals(variants.size, seen.size, "variants must hash differently from each other")
    }

    @Test
    fun decodeRejectsMalformedData() {
        val good = StateCodec.encode(sample())
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(ByteArray(0)) }
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(good.copyOf(good.size - 1)) }
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(good + byteArrayOf(0)) }
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(good.copyOf().also { it[0] = 99 }) }
        // bad cell kind of cell 0
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(good.copyOf().also { it[5] = 9 }) }
        // bad colour ordinal of cell 0 (kind virus)
        assertFailsWith<IllegalArgumentException> {
            StateCodec.decode(good.copyOf().also { it[5] = 1; it[6] = 7 })
        }
        // bad capsule flag
        val capsuleFlag = 5 + 3 * Board.WIDTH * Board.HEIGHT
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(good.copyOf().also { it[capsuleFlag] = 5 }) }
        // bad phase ordinal
        assertFailsWith<IllegalArgumentException> {
            StateCodec.decode(good.copyOf().also { it[capsuleFlag + 24] = 77 })
        }
    }

    @Test
    fun decodeRejectsBadResultAndGarbageQueue() {
        val s = sample().copy(capsule = null)
        val good = StateCodec.encode(s)
        // layout from the end: stats 24, result 1, garbage length 4
        val resultIdx = good.size - 24 - 1
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(good.copyOf().also { it[resultIdx] = 9 }) }
        assertFailsWith<IllegalArgumentException> {
            StateCodec.decode(good.copyOf().also { it[resultIdx - 1] = 1 })
        }
    }

    @Test
    fun decodeRejectsHugeCount() {
        val s = sample().copy(capsule = null)
        val good = StateCodec.encode(s)
        // clearing count sits after: version 1 + tick 4 + board 384 + capsule flag 1 + phase 1 + timer 4 + chain 4
        val idx = 1 + 4 + 3 * Board.WIDTH * Board.HEIGHT + 1 + 1 + 4 + 4
        val bad = good.copyOf().also { it[idx] = 0x7F }
        assertFailsWith<IllegalArgumentException> { StateCodec.decode(bad) }
    }
}

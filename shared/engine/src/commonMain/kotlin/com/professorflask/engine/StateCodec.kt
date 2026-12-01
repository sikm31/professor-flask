package com.professorflask.engine

import com.professorflask.rng.MatchRngSnapshot
import com.professorflask.rng.RngSnapshot

/**
 * Canonical byte serialization of [EngineState], FNV-1a 64 hash over it, and the inverse decoding
 * (the basis of Snapshot).
 *
 * All integers are big-endian; `Int` takes 4 bytes, `Long` 8 bytes. Fixed field order:
 *
 * | # | Field | Bytes |
 * |---|-------|-------|
 * | 0 | format version ([FORMAT_VERSION]) | 1 |
 * | 1 | `tick` | 4 |
 * | 2 | board, 128 cells row-major; per cell: kind (0 empty, 1 virus, 2 half), colour ordinal (0 if empty), link ordinal (0 unless half) | 3 x 128 |
 * | 3 | capsule: presence (0/1); if 1: row, col (4 each), rotation ordinal (1), first and second colour ordinals (1 each), gravityCounter, lockTimer, lockResets (4 each) | 1 or 24 |
 * | 4 | phase ordinal (1), phaseTimer (4), chain (4), clearing count (4), then per cell row, col (4 each) | 13 + 8n |
 * | 5 | RNG states viruses, capsules, garbage (8 each); bag size (4) and pairs (2 each); bagIndex (4); next pair (2) | 24 + 4 + 2n + 4 + 2 |
 * | 6 | gravityInterval, capsulesUntilSpeedup (4 each) | 8 |
 * | 7 | garbage queue length (always 0 in stage 1; entries will follow when added) | 4 |
 * | 8 | result (0 in progress, 1 won, 2 lost) | 1 |
 * | 9 | MatchStats: ticks, virusesCleared, capsulesUsed, maxChain, garbageSent, garbageReceived (4 each) | 24 |
 *
 * The `viruses` RNG stream never advances after setup, so including it costs nothing in the hash and
 * keeps the snapshot lossless. The bag and `next` are derived from the `capsules` stream but are stored
 * explicitly because the stream has already advanced past them.
 *
 * Rule: a new state field means an extension of this serialization. Add it to [encode] and [decode]
 * (bump [FORMAT_VERSION] when the layout changes) and add a test that changing it changes the hash.
 * Not hashed: rendering, time, gestures, the opponent's board.
 */
internal object StateCodec {
    /** Layout version, the first byte of the serialization. */
    const val FORMAT_VERSION: Int = 1

    private const val FNV_OFFSET: Long = -0x340d631b7bdddcdbL // 0xCBF29CE484222325
    private const val FNV_PRIME: Long = 0x100000001b3L

    /** FNV-1a 64 over [bytes]. */
    fun fnv1a64(bytes: ByteArray): Long {
        var h = FNV_OFFSET
        for (b in bytes) {
            h = (h xor (b.toLong() and 0xFF)) * FNV_PRIME
        }
        return h
    }

    /** State hash: FNV-1a 64 of [encode]. */
    fun hash(state: EngineState): Long = fnv1a64(encode(state))

    /** Canonical serialization of [state]. */
    fun encode(state: EngineState): ByteArray {
        val w = Writer()
        w.byte(FORMAT_VERSION)
        w.int(state.tick)
        for (cell in state.board.toList()) {
            when (cell) {
                Cell.Empty -> {
                    w.byte(0)
                    w.byte(0)
                    w.byte(0)
                }
                is Cell.Virus -> {
                    w.byte(1)
                    w.byte(cell.color.ordinal)
                    w.byte(0)
                }
                is Cell.Half -> {
                    w.byte(2)
                    w.byte(cell.color.ordinal)
                    w.byte(cell.link.ordinal)
                }
            }
        }
        val c = state.capsule
        if (c == null) {
            w.byte(0)
        } else {
            w.byte(1)
            w.int(c.row)
            w.int(c.col)
            w.byte(c.rotation.ordinal)
            w.pair(c.colors)
            w.int(c.gravityCounter)
            w.int(c.lockTimer)
            w.int(c.lockResets)
        }
        w.byte(state.phase.ordinal)
        w.int(state.phaseTimer)
        w.int(state.chain)
        w.int(state.clearing.size)
        for (p in state.clearing) {
            w.int(p.row)
            w.int(p.col)
        }
        w.long(state.rng.viruses.state)
        w.long(state.rng.capsules.state)
        w.long(state.rng.garbage.state)
        w.int(state.bag.size)
        for (pair in state.bag) w.pair(pair)
        w.int(state.bagIndex)
        w.pair(state.next)
        w.int(state.gravityInterval)
        w.int(state.capsulesUntilSpeedup)
        w.int(0) // garbage queue length: not modelled in stage 1
        w.byte(
            when (state.result) {
                GameResult.InProgress -> 0
                GameResult.Won -> 1
                GameResult.Lost -> 2
            },
        )
        val s = state.stats
        w.int(s.ticks)
        w.int(s.virusesCleared)
        w.int(s.capsulesUsed)
        w.int(s.maxChain)
        w.int(s.garbageSent)
        w.int(s.garbageReceived)
        return w.toByteArray()
    }

    /**
     * Inverse of [encode]. Throws [IllegalArgumentException] on a wrong version, malformed or truncated
     * data, or trailing bytes.
     */
    fun decode(bytes: ByteArray): EngineState {
        val r = Reader(bytes)
        val version = r.byte()
        require(version == FORMAT_VERSION) { "Unsupported state format version: $version" }
        val tick = r.int()
        var board = Board.EMPTY
        for (i in 0 until Board.WIDTH * Board.HEIGHT) {
            val kind = r.byte()
            val color = r.byte()
            val link = r.byte()
            val cell = when (kind) {
                0 -> Cell.Empty
                1 -> Cell.Virus(r.enumAt(CapsuleColor.entries, color))
                2 -> Cell.Half(r.enumAt(CapsuleColor.entries, color), r.enumAt(Link.entries, link))
                else -> throw IllegalArgumentException("Bad cell kind: $kind")
            }
            if (cell != Cell.Empty) board = board.with(i / Board.WIDTH, i % Board.WIDTH, cell)
        }
        val capsule = when (val present = r.byte()) {
            0 -> null
            1 -> {
                val row = r.int()
                val col = r.int()
                val rotation = r.enumAt(Rotation.entries, r.byte())
                val colors = r.pair()
                ActiveCapsule(row, col, rotation, colors, r.int(), r.int(), r.int())
            }
            else -> throw IllegalArgumentException("Bad capsule flag: $present")
        }
        val phase = r.enumAt(Phase.entries, r.byte())
        val phaseTimer = r.int()
        val chain = r.int()
        val clearing = ArrayList<Position>()
        repeat(r.count()) { clearing.add(Position(r.int(), r.int())) }
        val rng = MatchRngSnapshot(RngSnapshot(r.long()), RngSnapshot(r.long()), RngSnapshot(r.long()))
        val bag = ArrayList<CapsulePair>()
        repeat(r.count()) { bag.add(r.pair()) }
        val bagIndex = r.int()
        val next = r.pair()
        val gravityInterval = r.int()
        val capsulesUntilSpeedup = r.int()
        require(r.int() == 0) { "Garbage queue is not supported in this format version" }
        val result = when (val code = r.byte()) {
            0 -> GameResult.InProgress
            1 -> GameResult.Won
            2 -> GameResult.Lost
            else -> throw IllegalArgumentException("Bad result code: $code")
        }
        val stats = MatchStats(r.int(), r.int(), r.int(), r.int(), r.int(), r.int())
        require(r.remaining() == 0) { "Trailing bytes: ${r.remaining()}" }
        return EngineState(
            tick = tick,
            board = board,
            capsule = capsule,
            bag = bag,
            bagIndex = bagIndex,
            next = next,
            phase = phase,
            phaseTimer = phaseTimer,
            chain = chain,
            clearing = clearing,
            rng = rng,
            gravityInterval = gravityInterval,
            capsulesUntilSpeedup = capsulesUntilSpeedup,
            result = result,
            stats = stats,
        )
    }

    private class Writer {
        private var buf = ByteArray(512)
        private var size = 0

        private fun ensure(extra: Int) {
            if (size + extra > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + extra))
        }

        fun byte(v: Int) {
            ensure(1)
            buf[size++] = v.toByte()
        }

        fun int(v: Int) {
            for (shift in 24 downTo 0 step 8) byte(v ushr shift)
        }

        fun long(v: Long) {
            for (shift in 56 downTo 0 step 8) byte((v ushr shift).toInt())
        }

        fun pair(p: CapsulePair) {
            byte(p.first.ordinal)
            byte(p.second.ordinal)
        }

        fun toByteArray(): ByteArray = buf.copyOf(size)
    }

    private class Reader(private val data: ByteArray) {
        private var pos = 0

        fun remaining(): Int = data.size - pos

        fun byte(): Int {
            require(pos < data.size) { "Truncated state data" }
            return data[pos++].toInt() and 0xFF
        }

        fun int(): Int {
            var v = 0
            repeat(4) { v = (v shl 8) or byte() }
            return v
        }

        fun long(): Long {
            var v = 0L
            repeat(8) { v = (v shl 8) or byte().toLong() }
            return v
        }

        /** Reads a non-negative element count that cannot exceed the remaining bytes. */
        fun count(): Int {
            val n = int()
            require(n in 0..remaining()) { "Bad count: $n" }
            return n
        }

        fun <T> enumAt(entries: List<T>, index: Int): T {
            require(index in entries.indices) { "Bad enum ordinal: $index" }
            return entries[index]
        }

        fun pair(): CapsulePair =
            CapsulePair(enumAt(CapsuleColor.entries, byte()), enumAt(CapsuleColor.entries, byte()))
    }
}

/** FNV-1a 64 hash of the canonical serialization of this state (see [StateCodec]). */
internal fun EngineState.stateHash(): Long = StateCodec.hash(this)

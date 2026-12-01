package com.professorflask.engine

/**
 * A golden file: a replay plus the reference results of playing it.
 *
 * Line-based UTF-8 text (see `docs/decisions/stage-1.md`). Blank lines and lines starting with `#` are ignored.
 * ```
 * PFREPLAY 1
 * engine <int>
 * seed <long>
 * level <int>
 * speed LOW|MED|HI
 * end <endTick>
 * <tick> <ACTION>          (one line per input)
 * hash <tick> <16 hex>     (every 60 ticks)
 * finalHash <16 hex>
 * result Won|Lost|InProgress
 * stats ticks=.. virusesCleared=.. capsulesUsed=.. maxChain=.. garbageSent=.. garbageReceived=..
 * ```
 */
data class GoldenFile(
    val replay: Replay,
    val hashes: List<Long>,
    val finalHash: Long,
    val result: GameResult,
    val stats: MatchStats,
) {
    /** Renders the file; [comment] becomes a `#` line after the magic line. */
    fun format(comment: String? = null): String = buildString {
        append("PFREPLAY 1\n")
        if (comment != null) append("# ").append(comment).append('\n')
        append("engine ").append(replay.engineVersion).append('\n')
        append("seed ").append(replay.seed).append('\n')
        append("level ").append(replay.level).append('\n')
        append("speed ").append(replay.speed.name).append('\n')
        append("end ").append(replay.endTick).append('\n')
        for (input in replay.inputs) append(input.tick).append(' ').append(input.action.name).append('\n')
        for ((i, h) in hashes.withIndex()) {
            append("hash ").append((i + 1) * EngineConfig.HASH_INTERVAL_TICKS).append(' ').append(hex(h)).append('\n')
        }
        append("finalHash ").append(hex(finalHash)).append('\n')
        append("result ").append(resultName(result)).append('\n')
        append("stats ticks=").append(stats.ticks)
            .append(" virusesCleared=").append(stats.virusesCleared)
            .append(" capsulesUsed=").append(stats.capsulesUsed)
            .append(" maxChain=").append(stats.maxChain)
            .append(" garbageSent=").append(stats.garbageSent)
            .append(" garbageReceived=").append(stats.garbageReceived)
            .append('\n')
    }

    companion object {
        /** Plays [replay] with the current engine and packs the results as reference values. */
        fun record(replay: Replay): GoldenFile {
            val r = replay(replay)
            return GoldenFile(replay, r.hashes, r.finalHash, r.result, r.stats)
        }

        fun hex(value: Long): String = value.toULong().toString(16).padStart(16, '0')

        fun resultName(result: GameResult): String = when (result) {
            GameResult.InProgress -> "InProgress"
            GameResult.Won -> "Won"
            GameResult.Lost -> "Lost"
        }

        /** Parses [text]; throws [IllegalArgumentException] with the line number on any error. */
        fun parse(text: String): GoldenFile {
            val lines = text.split('\n').map { it.trimEnd('\r') }
            var magicSeen = false
            var engine: Int? = null
            var seed: Long? = null
            var level: Int? = null
            var speed: Speed? = null
            var end: Int? = null
            val inputs = ArrayList<TickInput>()
            val hashes = ArrayList<Long>()
            var finalHash: Long? = null
            var result: GameResult? = null
            var stats: MatchStats? = null
            for ((index, raw) in lines.withIndex()) {
                val n = index + 1
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val p = line.split(' ').filter { it.isNotEmpty() }
                fun fail(msg: String): Nothing = throw IllegalArgumentException("Line $n: $msg ('$line')")
                if (!magicSeen) {
                    if (p != listOf("PFREPLAY", "1")) fail("expected 'PFREPLAY 1'")
                    magicSeen = true
                    continue
                }
                when (p[0]) {
                    "engine" -> engine = p.getOrNull(1)?.toIntOrNull() ?: fail("bad engine")
                    "seed" -> seed = p.getOrNull(1)?.toLongOrNull() ?: fail("bad seed")
                    "level" -> level = p.getOrNull(1)?.toIntOrNull() ?: fail("bad level")
                    "speed" -> speed = Speed.entries.firstOrNull { it.name == p.getOrNull(1) } ?: fail("bad speed")
                    "end" -> end = p.getOrNull(1)?.toIntOrNull() ?: fail("bad end")
                    "hash" -> {
                        val tick = p.getOrNull(1)?.toIntOrNull() ?: fail("bad hash tick")
                        if (tick != (hashes.size + 1) * EngineConfig.HASH_INTERVAL_TICKS) fail("unexpected hash tick")
                        hashes.add(parseHex(p.getOrNull(2)) ?: fail("bad hash value"))
                    }
                    "finalHash" -> finalHash = parseHex(p.getOrNull(1)) ?: fail("bad finalHash")
                    "result" -> result = when (p.getOrNull(1)) {
                        "Won" -> GameResult.Won
                        "Lost" -> GameResult.Lost
                        "InProgress" -> GameResult.InProgress
                        else -> fail("bad result")
                    }
                    "stats" -> {
                        val kv = p.drop(1).associate {
                            val i = it.indexOf('=')
                            if (i <= 0) fail("bad stats entry '$it'")
                            it.substring(0, i) to (it.substring(i + 1).toIntOrNull() ?: fail("bad stats value '$it'"))
                        }
                        fun field(name: String): Int = kv[name] ?: fail("stats: missing $name")
                        stats = MatchStats(
                            ticks = field("ticks"),
                            virusesCleared = field("virusesCleared"),
                            capsulesUsed = field("capsulesUsed"),
                            maxChain = field("maxChain"),
                            garbageSent = field("garbageSent"),
                            garbageReceived = field("garbageReceived"),
                        )
                    }
                    else -> {
                        val tick = p[0].toIntOrNull() ?: fail("unknown line")
                        val action = Action.entries.firstOrNull { it.name == p.getOrNull(1) } ?: fail("bad action")
                        inputs.add(TickInput(tick, action))
                    }
                }
            }
            require(magicSeen) { "Empty golden file" }
            fun <T : Any> need(v: T?, name: String): T = v ?: throw IllegalArgumentException("Missing '$name'")
            return GoldenFile(
                replay = Replay(
                    engineVersion = need(engine, "engine"),
                    seed = need(seed, "seed"),
                    level = need(level, "level"),
                    speed = need(speed, "speed"),
                    inputs = inputs,
                    endTick = need(end, "end"),
                ),
                hashes = hashes,
                finalHash = need(finalHash, "finalHash"),
                result = need(result, "result"),
                stats = need(stats, "stats"),
            )
        }

        private fun parseHex(s: String?): Long? =
            if (s == null || s.length != 16) null else s.toULongOrNull(16)?.toLong()
    }
}

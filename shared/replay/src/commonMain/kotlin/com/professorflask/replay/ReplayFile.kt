package com.professorflask.replay

import com.professorflask.engine.Action
import com.professorflask.engine.Replay
import com.professorflask.engine.Speed
import com.professorflask.engine.TickInput

/**
 * Text file format for [Replay] (UTF-8, `\n` line endings, ASCII only).
 *
 * ```
 * PFREPLAY 1
 * engine <int>
 * seed <long>
 * level <int>
 * speed LOW|MED|HI
 * end <endTick>
 * <tick> <ACTION>        (zero or more, in application order)
 * checksum <16 lowercase hex digits>
 * ```
 *
 * The checksum is FNV-1a 64 over the UTF-8 bytes of every preceding line, each including its `\n`.
 * The parser is strict: no blank lines, comments, extra spaces, `\r`, `+` signs or leading zeros;
 * the file must end with `\n` right after the checksum line. Ticks must be in `0 until end`, non-decreasing.
 * The engine version is read as data and is not compared with the current engine here; `replay()` does that.
 */
public object ReplayFile {
    /** Current file format version (the number after `PFREPLAY`). */
    public const val FORMAT_VERSION: Int = 1

    private const val MAGIC = "PFREPLAY"
    private const val FNV_OFFSET: Long = -3750763034362895579L // 0xcbf29ce484222325
    private const val FNV_PRIME: Long = 1099511628211L // 0x100000001b3
    private const val MIN_LINES = 7

    /** Encodes [replay] to the text format described in [ReplayFile]. */
    public fun encode(replay: Replay): String {
        val body = StringBuilder()
        body.append(MAGIC).append(' ').append(FORMAT_VERSION).append('\n')
        body.append("engine ").append(replay.engineVersion).append('\n')
        body.append("seed ").append(replay.seed).append('\n')
        body.append("level ").append(replay.level).append('\n')
        body.append("speed ").append(replay.speed.name).append('\n')
        body.append("end ").append(replay.endTick).append('\n')
        for (input in replay.inputs) {
            body.append(input.tick).append(' ').append(input.action.name).append('\n')
        }
        val sum = fnv1a64(body.toString())
        return body.append("checksum ").append(hex16(sum)).append('\n').toString()
    }

    /**
     * Decodes [text] produced by [encode].
     *
     * @throws IllegalArgumentException with the 1-based line number on any format violation,
     * unknown version, unknown action, tick-order violation or checksum mismatch.
     */
    @Suppress("CyclomaticComplexMethod")
    public fun decode(text: String): Replay {
        require(text.endsWith("\n")) { "Line ${text.count { it == '\n' } + 1}: file must end with a newline" }
        val lines = text.substring(0, text.length - 1).split('\n')
        val last = lines.size
        require(last >= MIN_LINES) { "Line $last: truncated file, expected at least $MIN_LINES lines" }

        val header = lines[0].split(' ')
        require(header.size == 2 && header[0] == MAGIC) { "Line 1: expected '$MAGIC <version>'" }
        val version = intOf(header[1], 1, "version")
        require(version == FORMAT_VERSION) { "Line 1: unsupported format version $version, expected $FORMAT_VERSION" }

        val engine = intOf(field(lines[1], 2, "engine"), 2, "engine")
        val seed = longOf(field(lines[2], 3, "seed"), 3)
        val level = intOf(field(lines[3], 4, "level"), 4, "level")
        val speedName = field(lines[4], 5, "speed")
        val speed = Speed.entries.firstOrNull { it.name == speedName }
            ?: throw IllegalArgumentException("Line 5: unknown speed '$speedName'")
        val end = intOf(field(lines[5], 6, "end"), 6, "end")
        require(end >= 0) { "Line 6: end must be >= 0" }

        val inputs = ArrayList<TickInput>(last - MIN_LINES)
        var previous = 0
        for (i in 6 until last - 1) {
            val n = i + 1
            val parts = lines[i].split(' ')
            require(parts.size == 2) { "Line $n: expected '<tick> <ACTION>'" }
            val tick = intOf(parts[0], n, "tick")
            val action = Action.entries.firstOrNull { it.name == parts[1] }
                ?: throw IllegalArgumentException("Line $n: unknown action '${parts[1]}'")
            require(tick >= 0) { "Line $n: negative tick $tick" }
            require(tick < end) { "Line $n: tick $tick is not before end $end" }
            require(tick >= previous) { "Line $n: tick $tick is lower than previous tick $previous" }
            previous = tick
            inputs.add(TickInput(tick, action))
        }

        val declared = field(lines[last - 1], last, "checksum")
        require(declared.length == 16 && declared.all { it in '0'..'9' || it in 'a'..'f' }) {
            "Line $last: checksum must be 16 lowercase hex digits"
        }
        val covered = text.substring(0, text.length - lines[last - 1].length - 1)
        val actual = hex16(fnv1a64(covered))
        require(declared == actual) { "Line $last: checksum mismatch, file is corrupted" }

        return Replay(engine, seed, level, speed, inputs, end)
    }

    private fun field(line: String, n: Int, name: String): String {
        val prefix = "$name "
        require(line.startsWith(prefix) && line.length > prefix.length) { "Line $n: expected '$name <value>'" }
        return line.substring(prefix.length)
    }

    private fun intOf(s: String, n: Int, name: String): Int {
        val v = s.toIntOrNull()
        require(v != null && v.toString() == s) { "Line $n: invalid $name '$s'" }
        return v
    }

    private fun longOf(s: String, n: Int): Long {
        val v = s.toLongOrNull()
        require(v != null && v.toString() == s) { "Line $n: invalid seed '$s'" }
        return v
    }

    private fun fnv1a64(s: String): Long {
        var h = FNV_OFFSET
        for (b in s.encodeToByteArray()) {
            h = (h xor (b.toLong() and 0xFF)) * FNV_PRIME
        }
        return h
    }

    private fun hex16(v: Long): String {
        val digits = "0123456789abcdef"
        val sb = StringBuilder(16)
        for (shift in 60 downTo 0 step 4) sb.append(digits[((v ushr shift) and 0xF).toInt()])
        return sb.toString()
    }
}

package com.professorflask.engine

/** Inclusive range of rows where viruses may be placed (row 0 is the top). */
public data class VirusZone(public val topRow: Int, public val bottomRow: Int) {
    init {
        require(topRow in 0..bottomRow && bottomRow < Board.HEIGHT) { "Invalid zone $topRow..$bottomRow" }
    }

    /** Number of rows in the zone. */
    public val rows: Int get() = bottomRow - topRow + 1

    /** True if [row] belongs to the zone. */
    public operator fun contains(row: Int): Boolean = row in topRow..bottomRow
}

/** Level parameters for the campaign (levels 0..20). */
public object LevelTable {
    /** First level. */
    public const val MIN_LEVEL: Int = 0

    /** Last level. */
    public const val MAX_LEVEL: Int = 20

    /** Upper limit of the virus count. */
    public const val MAX_VIRUSES: Int = 84

    /** Campaign speed of [level]: 0-6 LOW, 7-13 MED, 14-20 HI. */
    public fun speed(level: Int): Speed {
        checkLevel(level)
        return when {
            level <= 6 -> Speed.LOW
            level <= 13 -> Speed.MED
            else -> Speed.HI
        }
    }

    /** Number of viruses: `min(4 * (level + 1), 84)`. */
    public fun virusCount(level: Int): Int {
        checkLevel(level)
        return minOf(4 * (level + 1), MAX_VIRUSES)
    }

    /** Virus placement zone: 0-14 rows 6..15, 15-16 rows 5..15, 17-18 rows 4..15, 19-20 rows 3..15. */
    public fun zone(level: Int): VirusZone {
        checkLevel(level)
        val top = when {
            level <= 14 -> 6
            level <= 16 -> 5
            level <= 18 -> 4
            else -> 3
        }
        return VirusZone(top, Board.HEIGHT - 1)
    }

    private fun checkLevel(level: Int) {
        require(level in MIN_LEVEL..MAX_LEVEL) { "Level $level is outside $MIN_LEVEL..$MAX_LEVEL" }
    }
}

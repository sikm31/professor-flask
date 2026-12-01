package com.professorflask.engine

import com.professorflask.rng.Rng

private val COLORS: Array<CapsuleColor> = CapsuleColor.entries.toTypedArray()

/** Safety net against an endless loop; real dead ends are rare (see tests). */
private const val MAX_ATTEMPTS = 10_000

/**
 * Places the viruses of [level] on an empty board.
 *
 * Rules: count and zone come from [LevelTable]; the preferred colour of the i-th virus is
 * `[RED, YELLOW, BLUE][i % 3]`; no three or more same-colour viruses in a row horizontally or vertically.
 *
 * Exact RNG call order (part of the golden-hash contract; [rng] is the `viruses` stream):
 * 1. An attempt starts with an empty board. For i in `0 until count`:
 *    - the candidate list holds all empty zone cells in row-major order (top-to-bottom, left-to-right);
 *    - draw `rng.nextInt(candidates.size)` and take that cell;
 *    - colours are tried in this order: the preferred colour first, then the remaining colours in
 *      declaration order RED, YELLOW, BLUE; the first one that creates no run of 3+ is placed;
 *    - if no colour fits, remove the cell from the candidates (order of the rest is kept) and draw again
 *      with `rng.nextInt(candidates.size)`;
 *    - if the candidates run out (dead end), the whole attempt is discarded and a new attempt starts
 *      from an empty board, continuing the same [rng] (no re-seeding).
 * 2. Colour selection itself never consumes random numbers.
 *
 * @throws IllegalArgumentException if [level] is outside the campaign range.
 * @throws IllegalStateException if no valid layout was found in [MAX_ATTEMPTS] attempts.
 */
internal fun placeViruses(rng: Rng, level: Int): Board {
    val count = LevelTable.virusCount(level)
    val zone = LevelTable.zone(level)
    repeat(MAX_ATTEMPTS) {
        val board = tryPlace(rng, count, zone)
        if (board != null) return board
    }
    error("Could not place viruses for level $level in $MAX_ATTEMPTS attempts")
}

private fun tryPlace(rng: Rng, count: Int, zone: VirusZone): Board? {
    val colors = arrayOfNulls<CapsuleColor>(Board.WIDTH * Board.HEIGHT)
    for (i in 0 until count) {
        val candidates = ArrayList<Int>()
        for (row in zone.topRow..zone.bottomRow) {
            for (col in 0 until Board.WIDTH) {
                if (colors[row * Board.WIDTH + col] == null) candidates.add(row * Board.WIDTH + col)
            }
        }
        if (!placeOne(rng, colors, candidates, i % COLORS.size)) return null
    }
    return Board.of(colors.map { if (it == null) Cell.Empty else Cell.Virus(it) })
}

private fun placeOne(rng: Rng, colors: Array<CapsuleColor?>, candidates: MutableList<Int>, preferred: Int): Boolean {
    while (candidates.isNotEmpty()) {
        val index = rng.nextInt(candidates.size)
        val cell = candidates[index]
        val color = pickColor(colors, cell, preferred)
        if (color != null) {
            colors[cell] = color
            return true
        }
        candidates.removeAt(index)
    }
    return false
}

private fun pickColor(colors: Array<CapsuleColor?>, cell: Int, preferred: Int): CapsuleColor? {
    val row = cell / Board.WIDTH
    val col = cell % Board.WIDTH
    if (!makesTriple(colors, row, col, COLORS[preferred])) return COLORS[preferred]
    return COLORS.firstOrNull { it != COLORS[preferred] && !makesTriple(colors, row, col, it) }
}

private fun makesTriple(colors: Array<CapsuleColor?>, row: Int, col: Int, color: CapsuleColor): Boolean =
    1 + run(colors, row, col, 0, -1, color) + run(colors, row, col, 0, 1, color) >= 3 ||
        1 + run(colors, row, col, -1, 0, color) + run(colors, row, col, 1, 0, color) >= 3

/** Number of consecutive [color] cells starting next to ([row], [col]) in direction (dr, dc). */
private fun run(colors: Array<CapsuleColor?>, row: Int, col: Int, dr: Int, dc: Int, color: CapsuleColor): Int {
    var n = 0
    var r = row + dr
    var c = col + dc
    while (Board.inBounds(r, c) && colors[r * Board.WIDTH + c] == color) {
        n++
        r += dr
        c += dc
    }
    return n
}

package com.professorflask.engine

import com.professorflask.rng.MatchRng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class VirusPlacementTest {
    private fun place(seed: Long, level: Int): Board = placeViruses(MatchRng(seed).viruses, level)

    private fun virusAt(b: Board, r: Int, c: Int): CapsuleColor? =
        if (Board.inBounds(r, c)) (b[r, c] as? Cell.Virus)?.color else null

    private fun assertValid(b: Board, level: Int) {
        assertEquals(LevelTable.virusCount(level), b.virusCount(), "count, level $level")
        val zone = LevelTable.zone(level)
        for (r in 0 until Board.HEIGHT) for (c in 0 until Board.WIDTH) {
            val v = b[r, c]
            if (v is Cell.Empty) continue
            assertTrue(v is Cell.Virus)
            assertTrue(r in zone, "virus outside zone at $r,$c level $level")
            val color = v.color
            assertTrue(!(virusAt(b, r, c + 1) == color && virusAt(b, r, c + 2) == color), "h triple $r,$c")
            assertTrue(!(virusAt(b, r + 1, c) == color && virusAt(b, r + 2, c) == color), "v triple $r,$c")
        }
    }

    @Test
    fun allLevelsAndManySeedsAreValid() {
        for (level in 0..20) for (seed in 1L..100L) assertValid(place(seed, level), level)
    }

    @Test
    fun sameSeedSameBoard() {
        for (level in intArrayOf(0, 10, 20)) assertEquals(place(7, level), place(7, level))
    }

    @Test
    fun differentSeedsDiffer() {
        assertTrue(place(1, 10) != place(2, 10))
    }

    @Test
    fun colorsAreRoughlyBalanced() {
        val b = place(5, 20)
        val counts = b.toList().filterIsInstance<Cell.Virus>().groupingBy { it.color }.eachCount()
        for (c in CapsuleColor.entries) assertTrue((counts[c] ?: 0) in 20..36, "$c: $counts")
    }

    @Test
    fun rejectsBadLevel() {
        assertFailsWith<IllegalArgumentException> { place(1, 21) }
    }

    @Test
    fun snapshots() {
        for ((seed, level) in listOf(1L to 0, 42L to 10, 123456789L to 20)) {
            assertEquals(SNAPSHOTS.getValue(seed to level), render(place(seed, level)), "seed $seed level $level")
        }
    }

    private fun render(b: Board): String = (0 until Board.HEIGHT).joinToString("\n") { r ->
        (0 until Board.WIDTH).joinToString("") { c ->
            when (virusAt(b, r, c)) {
                CapsuleColor.RED -> "R"
                CapsuleColor.YELLOW -> "Y"
                CapsuleColor.BLUE -> "B"
                null -> "."
            }
        }
    }

    private companion object {
        val SNAPSHOTS: Map<Pair<Long, Int>, String> = mapOf(
            (1L to 0) to """
            ........
            ........
            ........
            ........
            ........
            ........
            ........
            ........
            ........
            ........
            ......R.
            ........
            ...B....
            ........
            .......R
            ...Y....
        """.trimIndent(),
            (42L to 10) to """
            ........
            ........
            ........
            ........
            ........
            ........
            B.RY..RR
            .YRB..YB
            R.Y..BYB
            ..Y...B.
            ....Y...
            BBRYY.YR
            B.BB.R.R
            YY...RB.
            Y.YB...R
            .RYYBRR.
        """.trimIndent(),
            (123456789L to 20) to """
            ........
            ........
            ........
            B.BRYYRY
            Y..Y.RYY
            RRYRYY.B
            RBR..BRY
            .R.YBBRR
            RYBBRRYB
            RYBR..BY
            YBRRB.BB
            BRRYYR..
            ...RR.YB
            YY.BBRBB
            YRYBRBYY
            RRYRBBR.
        """.trimIndent(),
        )
    }
}

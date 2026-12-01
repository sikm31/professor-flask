package com.professorflask.engine

/**
 * A simple greedy player used only to produce golden inputs. Deterministic: no randomness,
 * ties go to the first candidate in the fixed enumeration order (rotation, then column).
 *
 * For every new capsule it picks the landing (rotation, column) with the best static score
 * and then steers there one action every [ACTION_GAP] ticks, reading the real state each time.
 */
class GoldenBot {
    private var capsulesSeen = -1
    private var targetRotation = 0
    private var targetCol = 0
    private var ticksOnCapsule = 0

    /** Returns the action for the state [view] (the next step processes `view.tick`), or null to wait. */
    fun decide(view: GameView): Action? {
        val cap = view.capsule ?: return null
        if (view.phase != Phase.CONTROL) return null
        if (view.stats.capsulesUsed != capsulesSeen) {
            capsulesSeen = view.stats.capsulesUsed
            ticksOnCapsule = 0
            plan(view, cap)
        }
        val age = ticksOnCapsule++
        if (age % ACTION_GAP != 0) return null
        if (age > GIVE_UP_TICKS) return Action.HARD
        return when {
            cap.rotation.ordinal != targetRotation -> if (cap.row == 0) Action.SOFT else Action.ROT_CW
            cap.col < targetCol -> Action.RIGHT
            cap.col > targetCol -> Action.LEFT
            else -> Action.HARD
        }
    }

    private fun plan(view: GameView, cap: ActiveCapsule) {
        val grid = Grid.of(view.board)
        var best = Long.MIN_VALUE
        for (rot in Rotation.entries) {
            for (col in 0..maxCol(rot)) {
                val first = grid.drop(cap.colors, rot, col) ?: continue
                var total = first.gain
                // Look one capsule ahead: best follow-up on the board left by this placement.
                var bestNext = Long.MIN_VALUE
                for (rot2 in Rotation.entries) {
                    for (col2 in 0..maxCol(rot2)) {
                        val second = first.grid.drop(view.next, rot2, col2) ?: continue
                        val v = second.gain + second.grid.quality()
                        if (v > bestNext) bestNext = v
                    }
                }
                total += if (bestNext == Long.MIN_VALUE) -1_000_000L else bestNext
                if (total > best) {
                    best = total
                    targetRotation = rot.ordinal
                    targetCol = col
                }
            }
        }
    }

    private fun maxCol(rot: Rotation): Int =
        if (rot == Rotation.HORIZONTAL_AB || rot == Rotation.HORIZONTAL_BA) Board.WIDTH - 2 else Board.WIDTH - 1

    /** Result of dropping a capsule: the board afterwards and the points earned by clearing. */
    private class Drop(val grid: Grid, val gain: Long)

    /** Simplified board: colour per cell (-1 empty) and virus flags; halves fall independently (links ignored). */
    private class Grid(val color: IntArray, val virus: BooleanArray) {
        fun drop(colors: CapsulePair, rot: Rotation, col: Int): Drop? {
            val vertical = rot == Rotation.VERTICAL_AB || rot == Rotation.VERTICAL_BA
            var row = if (vertical) 1 else 0
            fun halves(r: Int) = ActiveCapsule(r, col, rot, colors, 0, 0, 0).halves()
            fun fits(r: Int) = halves(r).all { color[it.pos.row * W + it.pos.col] < 0 }
            fun inside(r: Int) = halves(r).all { Board.inBounds(it.pos.row, it.pos.col) }
            if (!inside(row) || !fits(row)) return null
            while (inside(row + 1) && fits(row + 1)) row++
            val next = Grid(color.copyOf(), virus.copyOf())
            for (h in halves(row)) next.color[h.pos.row * W + h.pos.col] = h.color.ordinal
            var gain = 0L
            var chain = 0
            while (true) {
                val marked = next.findLines()
                if (marked.none { it }) break
                chain++
                for (i in marked.indices) {
                    if (!marked[i]) continue
                    gain += if (next.virus[i]) VIRUS_POINTS else HALF_POINTS
                    next.color[i] = -1
                    next.virus[i] = false
                }
                gain += (chain - 1) * CHAIN_POINTS
                next.settle()
            }
            return Drop(next, gain)
        }

        fun findLines(): BooleanArray {
            val out = BooleanArray(color.size)
            for (r in 0 until Board.HEIGHT) {
                for (c in 0 until W) {
                    if (color[r * W + c] < 0) continue
                    if (run(r, c, 0, 1) >= 4) mark(out, r, c, 0, 1)
                    if (run(r, c, 1, 0) >= 4) mark(out, r, c, 1, 0)
                }
            }
            return out
        }

        /** Non-virus cells fall until supported; viruses never move. */
        fun settle() {
            var moved = true
            while (moved) {
                moved = false
                for (r in Board.HEIGHT - 2 downTo 0) {
                    for (c in 0 until W) {
                        val i = r * W + c
                        if (color[i] >= 0 && !virus[i] && color[i + W] < 0) {
                            color[i + W] = color[i]
                            color[i] = -1
                            moved = true
                        }
                    }
                }
            }
        }

        /** Static evaluation: reward same-colour runs, punish tall columns and a blocked spawn area. */
        fun quality(): Long {
            var q = 0L
            for (r in 0 until Board.HEIGHT) {
                for (c in 0 until W) {
                    if (color[r * W + c] < 0) continue
                    if (c == 0 || color[r * W + c - 1] != color[r * W + c]) {
                        val n = run(r, c, 0, 1)
                        q += (n - 1) * (n - 1) * RUN_POINTS
                    }
                    if (r == 0 || color[(r - 1) * W + c] != color[r * W + c]) {
                        val n = run(r, c, 1, 0)
                        q += (n - 1) * (n - 1) * RUN_POINTS
                    }
                }
            }
            for (c in 0 until W) {
                var top = Board.HEIGHT
                for (r in 0 until Board.HEIGHT) if (color[r * W + c] >= 0) { top = r; break }
                val h = Board.HEIGHT - top
                q -= h * h
                if ((c == 3 || c == 4) && top <= 2) q -= SPAWN_DANGER
            }
            return q
        }

        private fun run(r: Int, c: Int, dr: Int, dc: Int): Int {
            val k = color[r * W + c]
            var n = 1
            var rr = r + dr
            var cc = c + dc
            while (Board.inBounds(rr, cc) && color[rr * W + cc] == k) {
                n++
                rr += dr
                cc += dc
            }
            rr = r - dr
            cc = c - dc
            while (Board.inBounds(rr, cc) && color[rr * W + cc] == k) {
                n++
                rr -= dr
                cc -= dc
            }
            return n
        }

        private fun mark(out: BooleanArray, r: Int, c: Int, dr: Int, dc: Int) {
            val k = color[r * W + c]
            for (sign in intArrayOf(1, -1)) {
                var rr = r + (if (sign == 1) 0 else -dr)
                var cc = c + (if (sign == 1) 0 else -dc)
                while (Board.inBounds(rr, cc) && color[rr * W + cc] == k) {
                    out[rr * W + cc] = true
                    rr += sign * dr
                    cc += sign * dc
                }
            }
        }

        companion object {
            private const val W = Board.WIDTH
            private const val VIRUS_POINTS = 1000L
            private const val HALF_POINTS = 15L
            private const val CHAIN_POINTS = 400L
            private const val RUN_POINTS = 8L
            private const val SPAWN_DANGER = 5000L

            fun of(board: Board): Grid {
                val color = IntArray(W * Board.HEIGHT) { -1 }
                val virus = BooleanArray(W * Board.HEIGHT)
                for (r in 0 until Board.HEIGHT) {
                    for (c in 0 until W) {
                        when (val cell = board[r, c]) {
                            is Cell.Virus -> {
                                color[r * W + c] = cell.color.ordinal
                                virus[r * W + c] = true
                            }
                            is Cell.Half -> color[r * W + c] = cell.color.ordinal
                            Cell.Empty -> {}
                        }
                    }
                }
                return Grid(color, virus)
            }
        }
    }

    companion object {
        /** The bot acts once per this many ticks. */
        const val ACTION_GAP = 3

        /** After this many ticks on one capsule the bot just drops it. */
        const val GIVE_UP_TICKS = 150

        /**
         * Plays [level] at [speed] with [seed] until the game ends or [maxTicks] pass; returns the recorded replay.
         * The last input tick is always below the returned `endTick`.
         */
        fun play(seed: Long, level: Int, speed: Speed, maxTicks: Int): Replay {
            val engine = Engine.create(seed, level, speed)
            val bot = GoldenBot()
            val inputs = ArrayList<TickInput>()
            while (engine.state.tick < maxTicks && engine.result == GameResult.InProgress) {
                val action = bot.decide(engine.state)
                if (action != null) inputs.add(TickInput(engine.state.tick, action))
                engine.step(if (action == null) emptyList() else listOf(action))
            }
            return Replay(EngineConfig.ENGINE_VERSION, seed, level, speed, inputs, engine.state.tick)
        }
    }
}

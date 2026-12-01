package com.professorflask.engine

import com.professorflask.rng.MatchRng
import com.professorflask.rng.Rng

/**
 * Capsule rules over [EngineState]: bag and preview, spawn, shifts, rotation, gravity, lock delay and locking.
 * Pure functions: every call returns a new state; the only mutable thing is the capsule [Rng], which is
 * created from the state's RNG snapshot and written back.
 *
 * The step counter (`tick`, `stats.ticks`) is not touched here: `EngineImpl.step()` owns it.
 * After a lock the phase is only a placeholder ([Phase.SPAWN_DELAY]); `EngineImpl` immediately replaces it
 * with the clear/fall/spawn decision.
 */
internal object CapsuleLogic {

    /** Result of one call: the new state and the events it produced, in order. */
    class Outcome(val state: EngineState, val events: List<GameEvent>)

    /**
     * Builds the very first state: shuffles the first bag from the `capsules` stream of [matchRng], takes the preview and spawns
     * the first capsule (tick 0, [Phase.CONTROL], `capsulesUsed = 1`). If the spawn cells of [board] are
     * occupied the result is [GameResult.Lost].
     *
     * @param matchRng the match streams; `capsules` is advanced by the first bag, and the snapshot of all
     *   streams (viruses as left after placement, garbage untouched) is stored in the state.
     */
    fun initial(board: Board, matchRng: MatchRng, speed: Speed): Outcome {
        val bag = newBag(matchRng.capsules)
        val base = EngineState(
            tick = 0,
            board = board,
            capsule = null,
            bag = bag,
            bagIndex = 1,
            next = bag[0],
            phase = Phase.SPAWN_DELAY,
            phaseTimer = 0,
            chain = 0,
            clearing = emptyList(),
            rng = matchRng.snapshot(),
            gravityInterval = EngineConfig.initialInterval(speed),
            capsulesUntilSpeedup = EngineConfig.CAPSULES_PER_SPEEDUP,
            result = GameResult.InProgress,
            stats = MatchStats(),
        )
        return spawn(base, speed)
    }

    /** A bag: all 9 ordered colour pairs, shuffled by [rng]. */
    fun newBag(rng: Rng): List<CapsulePair> {
        val pairs = ArrayList<CapsulePair>(EngineConfig.BAG_SIZE)
        for (a in CapsuleColor.entries) for (b in CapsuleColor.entries) pairs.add(CapsulePair(a, b))
        rng.shuffle(pairs)
        return pairs
    }

    /**
     * Spawns the capsule shown as `next` at the spawn point and draws a new preview (refilling the bag when
     * it is used up). If a spawn cell is occupied, the game is lost and nothing else changes.
     * Interval of the n-th capsule is `max(min, initial - (n - 1) / 10)`.
     */
    fun spawn(state: EngineState, speed: Speed): Outcome {
        val left = Position(EngineConfig.SPAWN_ROW, EngineConfig.SPAWN_COL)
        val right = Position(EngineConfig.SPAWN_ROW, EngineConfig.SPAWN_COL + 1)
        if (state.board[left] != Cell.Empty || state.board[right] != Cell.Empty) {
            val lost = state.copy(
                capsule = null,
                phase = Phase.ENDED,
                phaseTimer = 0,
                result = GameResult.Lost,
            )
            return Outcome(lost, listOf(GameEvent.Lost))
        }
        val rng = Rng.fromSnapshot(state.rng.capsules)
        var bag = state.bag
        var index = state.bagIndex
        if (index >= bag.size) {
            bag = newBag(rng)
            index = 0
        }
        val newNext = bag[index]
        val n = state.stats.capsulesUsed + 1
        val capsule = ActiveCapsule(
            row = EngineConfig.SPAWN_ROW,
            col = EngineConfig.SPAWN_COL,
            rotation = Rotation.HORIZONTAL_AB,
            colors = state.next,
            gravityCounter = 0,
            lockTimer = EngineConfig.LOCK_DELAY,
            lockResets = 0,
        )
        val interval = maxOf(
            EngineConfig.minInterval(speed),
            EngineConfig.initialInterval(speed) - (n - 1) / EngineConfig.CAPSULES_PER_SPEEDUP,
        )
        val spawned = state.copy(
            capsule = capsule,
            bag = bag,
            bagIndex = index + 1,
            next = newNext,
            phase = Phase.CONTROL,
            phaseTimer = 0,
            chain = 0,
            rng = state.rng.copy(capsules = rng.snapshot()),
            gravityInterval = interval,
            capsulesUntilSpeedup = EngineConfig.CAPSULES_PER_SPEEDUP - (n - 1) % EngineConfig.CAPSULES_PER_SPEEDUP,
            stats = state.stats.copy(capsulesUsed = n),
        )
        return Outcome(spawned, listOf(GameEvent.CapsuleSpawned))
    }

    /**
     * Control phase of one tick: applies [inputs] in order, then gravity and lock delay.
     * HARD drops and locks at once and the rest of the inputs (and gravity) are skipped.
     * Does nothing unless the phase is [Phase.CONTROL].
     */
    fun control(state: EngineState, inputs: List<Action>): Outcome {
        val initialCap = state.capsule
        if (state.phase != Phase.CONTROL || initialCap == null) return Outcome(state, emptyList())
        var cap: ActiveCapsule = initialCap
        val board = state.board
        for (action in inputs) {
            when (action) {
                Action.LEFT -> cap = shifted(board, cap, -1)
                Action.RIGHT -> cap = shifted(board, cap, 1)
                Action.ROT_CW -> cap = rotated(board, cap, true)
                Action.ROT_CCW -> cap = rotated(board, cap, false)
                Action.SOFT -> {
                    if (!canMove(board, cap, 1, 0, cap.rotation)) return lock(state, cap)
                    cap = cap.copy(row = cap.row + 1, gravityCounter = 0, lockTimer = EngineConfig.LOCK_DELAY)
                }
                Action.HARD -> {
                    var dropped = cap
                    while (canMove(board, dropped, 1, 0, dropped.rotation)) dropped = dropped.copy(row = dropped.row + 1)
                    return lock(state, dropped)
                }
            }
        }
        if (isGrounded(board, cap)) {
            val timer = cap.lockTimer - 1
            if (timer <= 0) return lock(state, cap)
            cap = cap.copy(lockTimer = timer)
        } else {
            val counter = cap.gravityCounter + 1
            cap = if (counter >= state.gravityInterval) {
                cap.copy(row = cap.row + 1, gravityCounter = 0, lockTimer = EngineConfig.LOCK_DELAY)
            } else {
                cap.copy(gravityCounter = counter)
            }
        }
        return Outcome(state.copy(capsule = cap), emptyList())
    }

    /** True if the capsule cannot move one row down. */
    fun isGrounded(board: Board, cap: ActiveCapsule): Boolean = !canMove(board, cap, 1, 0, cap.rotation)

    private fun isFree(board: Board, row: Int, col: Int): Boolean =
        Board.inBounds(row, col) && board[row, col] == Cell.Empty

    private fun occupied(cap: ActiveCapsule, rotation: Rotation): List<Position> =
        cap.copy(rotation = rotation).halves().map { it.pos }

    private fun canMove(board: Board, cap: ActiveCapsule, dRow: Int, dCol: Int, rotation: Rotation): Boolean =
        occupied(cap.copy(row = cap.row + dRow, col = cap.col + dCol), rotation).all { isFree(board, it.row, it.col) }

    /** Applies the lock-delay reset rule after a successful shift or rotation to [moved]. */
    private fun afterMove(board: Board, before: ActiveCapsule, moved: ActiveCapsule): ActiveCapsule {
        if (!isGrounded(board, moved)) return moved.copy(lockTimer = EngineConfig.LOCK_DELAY)
        val wasGrounded = isGrounded(board, before)
        return if (wasGrounded && moved.lockResets < EngineConfig.MAX_LOCK_RESETS) {
            moved.copy(lockTimer = EngineConfig.LOCK_DELAY, lockResets = moved.lockResets + 1)
        } else {
            moved
        }
    }

    private fun shifted(board: Board, cap: ActiveCapsule, dCol: Int): ActiveCapsule {
        if (!canMove(board, cap, 0, dCol, cap.rotation)) return cap
        return afterMove(board, cap, cap.copy(col = cap.col + dCol))
    }

    private fun isHorizontal(r: Rotation) = r == Rotation.HORIZONTAL_AB || r == Rotation.HORIZONTAL_BA

    private fun rotated(board: Board, cap: ActiveCapsule, clockwise: Boolean): ActiveCapsule {
        val count = Rotation.entries.size
        val step = if (clockwise) 1 else count - 1
        val target = Rotation.entries[(cap.rotation.ordinal + step) % count]
        val result = if (isHorizontal(cap.rotation)) {
            // H -> V: the upper cell (row - 1, col) must be free, otherwise the rotation is cancelled.
            if (!canMove(board, cap, 0, 0, target)) return cap
            cap.copy(rotation = target)
        } else if (canMove(board, cap, 0, 0, target)) {
            // V -> H: the right cell is free.
            cap.copy(rotation = target)
        } else if (canMove(board, cap, 0, -1, target)) {
            // V -> H: right cell blocked, one shift to the left.
            cap.copy(col = cap.col - 1, rotation = target)
        } else {
            return cap
        }
        return afterMove(board, cap, result)
    }

    private fun lock(state: EngineState, cap: ActiveCapsule): Outcome {
        var board = state.board
        for (h in cap.halves()) board = board.with(h.pos.row, h.pos.col, Cell.Half(h.color, h.link))
        val locked = state.copy(
            board = board,
            capsule = null,
            phase = Phase.SPAWN_DELAY,
            phaseTimer = EngineConfig.SPAWN_DELAY,
        )
        return Outcome(locked, listOf(GameEvent.CapsuleLocked))
    }
}

package com.professorflask.engine

/** Something that happened during one tick. Renderers and servers subscribe to these. */
public sealed interface GameEvent {
    /** A new capsule appeared at the spawn point. */
    public data object CapsuleSpawned : GameEvent

    /** The active capsule was fixed on the board. */
    public data object CapsuleLocked : GameEvent

    /**
     * A clearing started. [chain] is the link number (1 = first clear, 2+ = chain),
     * [cells] are the cells being removed (row by row from the top, left to right), [viruses] how many of them are viruses.
     */
    public data class Cleared(
        public val chain: Int,
        public val cells: List<Position>,
        public val viruses: Int,
    ) : GameEvent

    /** The game was won. */
    public data object Won : GameEvent

    /** The game was lost. */
    public data object Lost : GameEvent
}

/**
 * One player's deterministic game. Same seed, level, speed and inputs always give the same states
 * and hashes on every platform. Not thread-safe.
 *
 * Rules of a tick:
 * - The first capsule appears right in [create]: tick 0, phase CONTROL, `capsulesUsed = 1`.
 *   `capsulesUsed` grows only on a successful spawn.
 * - Inside a tick the inputs are applied first, in list order, then gravity and lock delay.
 *   After HARD the remaining inputs of that tick are ignored.
 * - A cancelled rotation or shift does not spend a lock-delay reset. SOFT on the ground locks at once.
 * - The gravity interval of the n-th capsule is `max(min, initial - (n - 1) / 10)`.
 * - Sudden death is stage 3: only its constants exist in [EngineConfig].
 * - `result` is part of the state hash explicitly.
 */
public interface Engine {
    /** Immutable view of the current state. */
    public val state: GameView

    /** Shortcut for `state.result`. */
    public val result: GameResult

    /**
     * Simulates exactly one tick. [inputs] are the actions for this tick, applied in order;
     * they are ignored once the game is over. Returns the events of this tick in occurrence order.
     */
    public fun step(inputs: List<Action> = emptyList()): List<GameEvent>

    /** FNV-1a 64 hash of the canonical state serialization (see T07). */
    public fun stateHash(): Long

    public companion object {
        /**
         * Creates a new game: places the viruses of [level] and prepares the capsule bags from [seed].
         * [level] must be in `LevelTable.MIN_LEVEL..LevelTable.MAX_LEVEL`.
         */
        public fun create(seed: Long, level: Int, speed: Speed): Engine = EngineImpl.create(seed, level, speed)
    }
}

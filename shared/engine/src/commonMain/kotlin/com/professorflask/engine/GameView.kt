package com.professorflask.engine

import com.professorflask.rng.MatchRngSnapshot

/**
 * Orientation of the falling capsule. A is the first colour of the pair, B the second.
 * The declaration order is part of the serialization contract (ordinal is written into the state hash).
 */
public enum class Rotation {
    /** `[A][B]`, the spawn orientation. */
    HORIZONTAL_AB,

    /** A above B. Next clockwise step after [HORIZONTAL_AB]. */
    VERTICAL_AB,

    /** `[B][A]`. */
    HORIZONTAL_BA,

    /** B above A. Clockwise step from here returns to [HORIZONTAL_AB]. */
    VERTICAL_BA,
}

/** An ordered pair of colours: a capsule that has not been placed yet (e.g. the preview). */
public data class CapsulePair(public val first: CapsuleColor, public val second: CapsuleColor)

/** One half of the falling capsule with its absolute [pos], [color] and [link] to the other half. */
public data class CapsuleHalf(public val pos: Position, public val color: CapsuleColor, public val link: Link)

/**
 * The capsule under player control.
 *
 * ([row], [col]) is the rotation pivot: the bottom-left cell of the capsule's bounding box
 * (the left cell when horizontal, the lower cell when vertical).
 *
 * @property gravityCounter ticks accumulated towards the next gravity step.
 * @property lockTimer ticks left until lock while grounded; equals [EngineConfig.LOCK_DELAY] when not grounded.
 * @property lockResets how many times the lock delay was already restarted by a shift or rotation.
 */
public data class ActiveCapsule(
    public val row: Int,
    public val col: Int,
    public val rotation: Rotation,
    public val colors: CapsulePair,
    public val gravityCounter: Int,
    public val lockTimer: Int,
    public val lockResets: Int,
) {
    /** The two halves in their absolute board positions. */
    public fun halves(): List<CapsuleHalf> {
        val a = colors.first
        val b = colors.second
        return when (rotation) {
            Rotation.HORIZONTAL_AB -> listOf(
                CapsuleHalf(Position(row, col), a, Link.RIGHT),
                CapsuleHalf(Position(row, col + 1), b, Link.LEFT),
            )
            Rotation.VERTICAL_AB -> listOf(
                CapsuleHalf(Position(row - 1, col), a, Link.DOWN),
                CapsuleHalf(Position(row, col), b, Link.UP),
            )
            Rotation.HORIZONTAL_BA -> listOf(
                CapsuleHalf(Position(row, col), b, Link.RIGHT),
                CapsuleHalf(Position(row, col + 1), a, Link.LEFT),
            )
            Rotation.VERTICAL_BA -> listOf(
                CapsuleHalf(Position(row - 1, col), b, Link.DOWN),
                CapsuleHalf(Position(row, col), a, Link.UP),
            )
        }
    }
}

/**
 * What the engine is doing right now. The declaration order is part of the serialization contract.
 */
public enum class Phase {
    /** A capsule is under player control. */
    CONTROL,

    /** Lines of 4+ are being cleared (lasts [EngineConfig.CLEAR_TICKS]). */
    CLEARING,

    /** Unsupported halves are falling, one row per [EngineConfig.FALL_TICKS_PER_ROW] ticks. */
    FALLING,

    /** The board is stable; waiting [EngineConfig.SPAWN_DELAY] ticks before the next capsule. */
    SPAWN_DELAY,

    /** The game is over; see [GameView.result]. */
    ENDED,
}

/**
 * Deterministic match statistics. The server compares them with its own replay run.
 *
 * @property ticks ticks simulated so far.
 * @property virusesCleared viruses destroyed.
 * @property capsulesUsed capsules spawned (the first one counts).
 * @property maxChain longest chain reached (0 = nothing cleared yet, 1 = single clear).
 * @property garbageSent garbage halves sent to the opponent (duel only; 0 in stage 1).
 * @property garbageReceived garbage halves received (duel only; 0 in stage 1).
 */
public data class MatchStats(
    public val ticks: Int = 0,
    public val virusesCleared: Int = 0,
    public val capsulesUsed: Int = 0,
    public val maxChain: Int = 0,
    public val garbageSent: Int = 0,
    public val garbageReceived: Int = 0,
)

/** Outcome of a game. */
public sealed interface GameResult {
    /** The game continues. */
    public data object InProgress : GameResult

    /** All viruses destroyed. */
    public data object Won : GameResult

    /** The next capsule did not fit into the spawn cells. */
    public data object Lost : GameResult
}

/**
 * Immutable snapshot of one player's game for rendering, bots and tests.
 * Contains no references to engine internals; safe to keep across steps.
 *
 * @property tick number of steps already simulated (also the tick the next step will process).
 * @property board fixed cells (without the active capsule). While [Phase.CLEARING] the cells being
 * cleared stay on the board for all [EngineConfig.CLEAR_TICKS] ticks and are listed in [clearing];
 * they are removed when the phase ends.
 * @property clearing cells being cleared, row by row from the top, left to right; empty outside [Phase.CLEARING].
 * @property capsule the capsule under control; non-null only in [Phase.CONTROL].
 * @property next preview of the next capsule.
 * @property phase current phase.
 * @property phaseTicksLeft ticks left in the timed phase: [Phase.CLEARING] and [Phase.SPAWN_DELAY] count down
 * to the end of the phase; in [Phase.FALLING] it is the number of ticks until the next one-row step
 * (0 until [EngineConfig.FALL_TICKS_PER_ROW] - 1); 0 in [Phase.CONTROL] and [Phase.ENDED].
 * @property chain current chain link (0 outside a clearing sequence, 1 for the first clear, 2+ for a chain).
 * @property virusesLeft viruses still on the board.
 * @property gravityInterval current gravity interval in ticks per row.
 * @property result game outcome.
 * @property stats statistics.
 */
public data class GameView(
    public val tick: Int,
    public val board: Board,
    public val clearing: List<Position>,
    public val capsule: ActiveCapsule?,
    public val next: CapsulePair,
    public val phase: Phase,
    public val phaseTicksLeft: Int,
    public val chain: Int,
    public val virusesLeft: Int,
    public val gravityInterval: Int,
    public val result: GameResult,
    public val stats: MatchStats,
)


/**
 * Complete internal state of one player's game: everything that goes into the state hash (items 1-8
 * of the decisions) and into a future Snapshot. [GameView] is built from it via [toView].
 * The garbage queue is not modelled in stage 1 (serialized as length 0).
 * Rule: every new state field MUST extend [StateCodec] (encode, decode, hash-change test).
 *
 * @property bag the current capsule bag, [EngineConfig.BAG_SIZE] ordered pairs.
 * @property bagIndex index of the next pair to take from [bag].
 * @property clearing cells being cleared, row-major order.
 * @property phaseTimer meaning as [GameView.phaseTicksLeft].
 * @property capsulesUntilSpeedup capsules left until the next gravity interval decrease.
 */
internal data class EngineState(
    val tick: Int,
    val board: Board,
    val capsule: ActiveCapsule?,
    val bag: List<CapsulePair>,
    val bagIndex: Int,
    val next: CapsulePair,
    val phase: Phase,
    val phaseTimer: Int,
    val chain: Int,
    val clearing: List<Position>,
    val rng: MatchRngSnapshot,
    val gravityInterval: Int,
    val capsulesUntilSpeedup: Int,
    val result: GameResult,
    val stats: MatchStats,
) {
    /** Builds the public immutable view. */
    fun toView(): GameView = GameView(
        tick = tick,
        board = board,
        clearing = clearing,
        capsule = capsule,
        next = next,
        phase = phase,
        phaseTicksLeft = phaseTimer,
        chain = chain,
        virusesLeft = board.virusCount(),
        gravityInterval = gravityInterval,
        result = result,
        stats = stats,
    )
}

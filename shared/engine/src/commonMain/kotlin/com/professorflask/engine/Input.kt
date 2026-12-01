package com.professorflask.engine

/**
 * Player action. The same set is used by humans, the bot and replays.
 * The declaration order is part of the serialization contract.
 */
public enum class Action {
    /** Move the capsule one column left. */
    LEFT,

    /** Move the capsule one column right. */
    RIGHT,

    /** Rotate clockwise. */
    ROT_CW,

    /** Rotate counter-clockwise. */
    ROT_CCW,

    /** Drop one row immediately and reset the gravity counter. */
    SOFT,

    /** Drop to the bottom and lock in the same tick. */
    HARD,
}

/**
 * An [action] applied at [tick].
 *
 * [tick] is the value of [GameView.tick] before the step that consumes the action
 * (the first step of a match is tick 0). Several inputs may share a tick; they are applied in list order.
 */
public data class TickInput(public val tick: Int, public val action: Action)

/** Gravity speed class. The concrete tick intervals live in [EngineConfig]. */
public enum class Speed {
    /** Slow. */
    LOW,

    /** Medium. */
    MED,

    /** Fast. */
    HI,
}

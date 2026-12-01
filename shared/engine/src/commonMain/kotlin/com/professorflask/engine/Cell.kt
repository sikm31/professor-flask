package com.professorflask.engine

/**
 * Direction from a capsule half to the other half of the same capsule.
 * The declaration order is part of the serialization contract.
 */
public enum class Link {
    /** No partner: a single half left after its partner was cleared. */
    NONE,

    /** The partner is in the cell to the left. */
    LEFT,

    /** The partner is in the cell to the right. */
    RIGHT,

    /** The partner is in the cell above (row - 1). */
    UP,

    /** The partner is in the cell below (row + 1). */
    DOWN,
}

/** Content of one board cell. Immutable. */
public sealed interface Cell {
    /** An empty cell. */
    public data object Empty : Cell

    /** A virus of the given [color]. Viruses never move and have no link. */
    public data class Virus(public val color: CapsuleColor) : Cell

    /** A fixed capsule half of the given [color], linked to its partner in direction [link]. */
    public data class Half(public val color: CapsuleColor, public val link: Link = Link.NONE) : Cell
}

/** Board coordinate. Row 0 is the top of the board; column 0 is the left edge. */
public data class Position(public val row: Int, public val col: Int)

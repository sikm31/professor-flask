package com.professorflask.engine

/**
 * Colour of a virus or a capsule half.
 *
 * The declaration order (RED, YELLOW, BLUE) is part of the contract: it defines the colour
 * cycle used when placing viruses and the order in which conflicting colours are tried.
 */
public enum class CapsuleColor {
    /** Red. Render colour `#E8463A`, circle shape. */
    RED,

    /** Yellow. Render colour `#F5C542`, triangle shape. */
    YELLOW,

    /** Blue. Render colour `#3A7BE8`, square shape. */
    BLUE,
}

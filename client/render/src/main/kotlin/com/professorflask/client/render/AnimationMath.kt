package com.professorflask.client.render

/** Animation durations in engine ticks. Passed in by the caller; the renderer knows nothing about the engine config. */
class AnimationParams(
    val clearTicks: Int = 20,
    val fallTicksPerRow: Int = 4,
    val shiftTicks: Int = 3,
    val flashTicks: Int = 12,
) {
    init {
        require(clearTicks > 0 && fallTicksPerRow > 0 && shiftTicks > 0 && flashTicks > 0) { "durations must be > 0" }
    }
}

/**
 * Pure functions mapping (elapsed ticks + fraction of the current tick) to visual parameters.
 * No state, no allocation. Interpolation lives only here, never in the engine.
 */
object AnimationMath {
    /** End of the blink phase in the clear animation (the rest is shrink + fade). */
    const val CLEAR_BLINK_END = 0.4f

    /** Progress 0..1 of an animation lasting [duration] ticks; [fraction] is the time inside the current tick. */
    fun progress(elapsedTicks: Int, fraction: Float, duration: Int): Float {
        if (duration <= 0) return 1f
        val p = (elapsedTicks + fraction) / duration
        return if (p < 0f) 0f else if (p > 1f) 1f else p
    }

    /** Linear slide from [from] to [to] over [duration] ticks (shifts and one-row capsule steps). */
    fun slide(from: Float, to: Float, elapsedTicks: Int, fraction: Float, duration: Int): Float =
        from + (to - from) * progress(elapsedTicks, fraction, duration)

    /** Row position (float) of a half falling from [fromRow] to [toRow]: ease-in (gravity), [ticksPerRow] per row. */
    fun fallRow(fromRow: Int, toRow: Int, elapsedTicks: Int, fraction: Float, ticksPerRow: Int): Float {
        val rows = toRow - fromRow
        if (rows <= 0) return toRow.toFloat()
        val p = progress(elapsedTicks, fraction, rows * ticksPerRow)
        return fromRow + rows * p * p
    }

    /** Total fall duration in ticks. */
    fun fallDuration(fromRow: Int, toRow: Int, ticksPerRow: Int): Int = maxOf(0, toRow - fromRow) * ticksPerRow

    private fun shrinkPhase(p: Float): Float =
        if (p <= CLEAR_BLINK_END) 0f else ((p - CLEAR_BLINK_END) / (1f - CLEAR_BLINK_END)).coerceAtMost(1f)

    /** Size of a clearing cell: full during blink, then shrinks to 0. */
    fun clearScale(p: Float): Float {
        val q = shrinkPhase(p)
        return 1f - q * q
    }

    /** Opacity of a clearing cell: opaque during blink, then fades out. */
    fun clearAlpha(p: Float): Float = 1f - shrinkPhase(p)

    /** White glow over a clearing cell: alternates during blink (10 steps per full clear), 0 afterwards. */
    fun clearGlow(p: Float): Float {
        if (p >= CLEAR_BLINK_END) return 0f
        return if ((p * 10f).toInt() % 2 == 0) 0.85f else 0.25f
    }

    /** Whole-board flash on a chain; none for chain < 2, grows with chain length, caps at 0.6. */
    fun flashAlpha(p: Float, chain: Int): Float {
        if (chain < 2 || p >= 1f) return 0f
        val strength = minOf(chain * 0.15f, 0.6f)
        val inv = 1f - p
        return strength * inv * inv
    }
}

package com.professorflask.client.render

/**
 * Mutable, reusable animation state (all arrays preallocated; no allocation after construction).
 *
 * Usage: call [advance] once per engine tick with the new tick number and the active capsule,
 * report events ([addClearing], [addFall], [flash]) for that tick, then draw with
 * `(tick, fraction)` where fraction is the share of the current tick elapsed on the frame clock.
 * The board passed to the canvas is the state AFTER the event: cells reported by [addClearing] must be
 * blank on the board (the engine keeps them until the phase ends, so the UI adapter blanks them), fallen
 * halves are already at their final row; this class only describes the transition.
 */
class AnimationState(
    val params: AnimationParams = AnimationParams(),
    private val cols: Int = RenderBoard.COLS,
    rows: Int = RenderBoard.ROWS,
) {
    private val capacity = cols * rows

    // Clearing ghosts: cells being cleared that still fade out (read-only counts are public for tests/diagnostics).
    var clearCount = 0
        private set
    internal val clearRow = IntArray(capacity)
    internal val clearCol = IntArray(capacity)
    internal val clearCell = IntArray(capacity)
    internal var clearStart = 0

    // Falling halves. fallAt[destination cell index] = fall index or -1.
    var fallCount = 0
        private set
    internal val fallFromRow = IntArray(capacity)
    internal val fallToRow = IntArray(capacity)
    internal val fallCol = IntArray(capacity)
    internal val fallCell = IntArray(capacity)
    internal val fallStart = IntArray(capacity)
    private val fallAt = IntArray(capacity) { -1 }

    // Chain flash.
    var flashChain = 0
        private set
    internal var flashStart = 0

    // Active capsule slide.
    internal var hasActive = false
        private set
    private var toR1 = 0
    private var toC1 = 0
    private var toR2 = 0
    private var toC2 = 0
    private var fromR1 = 0f
    private var fromC1 = 0f
    private var fromR2 = 0f
    private var fromC2 = 0f
    private var slideStart = 0

    /** Displayed (interpolated) active capsule, filled by [resolveActive]. */
    internal var shownR1 = 0f
        private set
    internal var shownC1 = 0f
        private set
    internal var shownR2 = 0f
        private set
    internal var shownC2 = 0f
        private set

    fun addClearing(row: Int, col: Int, cell: Int, tick: Int) {
        if (clearCount == 0) clearStart = tick
        if (clearCount >= capacity) return
        clearRow[clearCount] = row
        clearCol[clearCount] = col
        clearCell[clearCount] = cell
        clearCount++
    }

    /** A half that ended at ([toRow], [col]) after falling from [fromRow]; [cell] is its packed value. */
    fun addFall(col: Int, fromRow: Int, toRow: Int, cell: Int, tick: Int) {
        if (toRow <= fromRow || fallCount >= capacity) return
        val i = fallCount++
        fallCol[i] = col
        fallFromRow[i] = fromRow
        fallToRow[i] = toRow
        fallCell[i] = cell
        fallStart[i] = tick
        fallAt[toRow * cols + col] = i
    }

    /** Chain flash; [chain] is the 1-based chain step (visible from 2). */
    fun flash(chain: Int, tick: Int) {
        flashChain = chain
        flashStart = tick
    }

    /** True if the half destined for (row, col) is still in flight and must not be drawn there yet. */
    internal fun isFalling(row: Int, col: Int, tick: Int, fraction: Float): Boolean {
        val i = fallAt[row * cols + col]
        if (i < 0) return false
        val duration = AnimationMath.fallDuration(fallFromRow[i], fallToRow[i], params.fallTicksPerRow)
        return AnimationMath.progress(tick - fallStart[i], fraction, duration) < 1f
    }

    /** Call once per engine tick (before reporting that tick's events) with the active capsule or null. */
    fun advance(tick: Int, active: RenderCapsule?) {
        pruneFinished(tick)
        if (active == null) {
            hasActive = false
            return
        }
        if (!hasActive) {
            snapTo(active, tick)
            return
        }
        if (active.row1 == toR1 && active.col1 == toC1 && active.row2 == toR2 && active.col2 == toC2) return
        val sameShape = (active.row2 - active.row1 == toR2 - toR1) && (active.col2 - active.col1 == toC2 - toC1)
        if (sameShape) {
            // Continue from where the capsule is currently shown, so retargeting never jumps.
            resolveActive(tick, 0f)
            fromR1 = shownR1; fromC1 = shownC1; fromR2 = shownR2; fromC2 = shownC2
            toR1 = active.row1; toC1 = active.col1; toR2 = active.row2; toC2 = active.col2
            slideStart = tick
        } else {
            snapTo(active, tick) // rotation: snap, a lerp would swing the halves through each other
        }
    }

    private fun snapTo(a: RenderCapsule, tick: Int) {
        hasActive = true
        toR1 = a.row1; toC1 = a.col1; toR2 = a.row2; toC2 = a.col2
        fromR1 = a.row1.toFloat(); fromC1 = a.col1.toFloat()
        fromR2 = a.row2.toFloat(); fromC2 = a.col2.toFloat()
        slideStart = tick
    }

    /** Computes [shownR1] etc. Vertical steps use the fall duration, sideways ones the shift duration. */
    internal fun resolveActive(tick: Int, fraction: Float) {
        val e = tick - slideStart
        val vertical = toR1.toFloat() != fromR1 || toR2.toFloat() != fromR2
        val dur = if (vertical) params.fallTicksPerRow else params.shiftTicks
        shownR1 = AnimationMath.slide(fromR1, toR1.toFloat(), e, fraction, dur)
        shownC1 = AnimationMath.slide(fromC1, toC1.toFloat(), e, fraction, dur)
        shownR2 = AnimationMath.slide(fromR2, toR2.toFloat(), e, fraction, dur)
        shownC2 = AnimationMath.slide(fromC2, toC2.toFloat(), e, fraction, dur)
    }

    private fun pruneFinished(tick: Int) {
        if (clearCount > 0 && tick - clearStart >= params.clearTicks) clearCount = 0
        if (fallCount > 0) {
            var allDone = true
            for (i in 0 until fallCount) {
                val d = AnimationMath.fallDuration(fallFromRow[i], fallToRow[i], params.fallTicksPerRow)
                if (tick - fallStart[i] < d) {
                    allDone = false
                    break
                }
            }
            if (allDone) {
                for (i in 0 until fallCount) fallAt[fallToRow[i] * cols + fallCol[i]] = -1
                fallCount = 0
            }
        }
        if (flashChain > 0 && tick - flashStart >= params.flashTicks) flashChain = 0
    }
}

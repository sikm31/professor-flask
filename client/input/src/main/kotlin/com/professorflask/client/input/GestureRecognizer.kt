package com.professorflask.client.input

import kotlin.math.abs

/**
 * Pure-Kotlin touch gesture recognizer (no Android dependencies).
 *
 * Feed it one pointer's events (coordinates in dp, timestamps in ms from the event source);
 * every method returns the commands produced by that event. Single-threaded.
 *
 * - Gesture starts once the distance from the down point reaches touchSlop; the axis is then locked
 *   (horizontal if |dx| >= |dy|, otherwise vertical).
 * - Horizontal: every full `columnDp` of drag from the down point is one LEFT/RIGHT; dragging back emits opposite commands.
 * - Vertical (downward only): SOFT per full `softStepDp`; a flick (velocity > threshold and
 *   dy >= min distance) emits HARD and blocks input until [onSpawn].
 * - Tap (distance < slop, duration < tapMax) emits ROT_CW, or ROT_CCW on the left half if split rotate is on.
 */
class GestureRecognizer(var config: GestureConfig = GestureConfig()) {

    private enum class Phase { IDLE, PENDING, HORIZONTAL, VERTICAL, DONE }

    private var phase = Phase.IDLE
    private var blocked = false
    private var startX = 0f
    private var startY = 0f
    private var startTime = 0L
    private var widthDp = 0f
    private var columnsEmitted = 0
    private var softEmitted = 0

    private val sampleY = FloatArray(SAMPLES)
    private val sampleT = LongArray(SAMPLES)
    private var sampleCount = 0
    private var sampleHead = 0

    /** True after HARD until [onSpawn]. */
    val isBlocked: Boolean get() = blocked

    /** Signals that a new capsule has spawned; input is accepted again from the next touch. */
    fun onSpawn() {
        blocked = false
    }

    /** @param widthDp width of the touch area, used only for the split-rotate half. */
    fun onDown(xDp: Float, yDp: Float, timeMs: Long, widthDp: Float): List<InputCommand> {
        phase = Phase.PENDING
        startX = xDp
        startY = yDp
        startTime = timeMs
        this.widthDp = widthDp
        columnsEmitted = 0
        softEmitted = 0
        sampleCount = 0
        sampleHead = 0
        addSample(yDp, timeMs)
        return NONE
    }

    fun onMove(xDp: Float, yDp: Float, timeMs: Long): List<InputCommand> {
        if (phase == Phase.IDLE || phase == Phase.DONE) return NONE
        addSample(yDp, timeMs)
        val dx = xDp - startX
        val dy = yDp - startY
        if (phase == Phase.PENDING) {
            if (dx * dx + dy * dy < config.touchSlopDp * config.touchSlopDp) return NONE
            phase = if (abs(dx) >= abs(dy)) Phase.HORIZONTAL else Phase.VERTICAL
        }
        return when (phase) {
            Phase.HORIZONTAL -> horizontal(dx)
            Phase.VERTICAL -> vertical(dy)
            else -> NONE
        }
    }

    fun onUp(xDp: Float, yDp: Float, timeMs: Long): List<InputCommand> {
        val result = when (phase) {
            Phase.PENDING -> tap(xDp, timeMs)
            Phase.HORIZONTAL, Phase.VERTICAL -> onMove(xDp, yDp, timeMs)
            else -> NONE
        }
        phase = Phase.IDLE
        return result
    }

    fun onCancel() {
        phase = Phase.IDLE
    }

    private fun tap(xDp: Float, timeMs: Long): List<InputCommand> {
        if (blocked || timeMs - startTime >= config.tapMaxMillis) return NONE
        val left = xDp < widthDp / 2f
        return if (config.splitRotate && left) CCW else CW
    }

    private fun horizontal(dx: Float): List<InputCommand> {
        if (blocked) return NONE
        val target = (dx / config.effectiveColumnDp).toInt() // truncates toward zero
        val delta = target - columnsEmitted
        if (delta == 0) return NONE
        columnsEmitted = target
        val cmd = if (delta > 0) InputCommand.RIGHT else InputCommand.LEFT
        return List(abs(delta)) { cmd }
    }

    private fun vertical(dy: Float): List<InputCommand> {
        if (blocked || dy <= 0f) return NONE
        if (dy >= config.flickMinDistanceDp && velocity() > config.flickVelocityDpPerSec) {
            blocked = true
            phase = Phase.DONE
            return HARD
        }
        val target = (dy / config.softStepDp).toInt()
        val delta = target - softEmitted
        if (delta <= 0) return NONE
        softEmitted = target
        return List(delta) { InputCommand.SOFT }
    }

    /** Downward velocity (dp/s) over the last [GestureConfig.velocityWindowMillis]; needs two samples. */
    private fun velocity(): Float {
        if (sampleCount < 2) return 0f
        val newest = index(sampleCount - 1)
        // Always use at least the previous sample, then extend back while inside the window.
        var oldest = index(sampleCount - 2)
        var i = sampleCount - 3
        while (i >= 0) {
            val idx = index(i)
            if (sampleT[newest] - sampleT[idx] > config.velocityWindowMillis) break
            oldest = idx
            i--
        }
        val dt = sampleT[newest] - sampleT[oldest]
        if (dt <= 0L) return 0f
        return (sampleY[newest] - sampleY[oldest]) * 1000f / dt
    }

    private fun index(logical: Int): Int = (sampleHead + logical) % SAMPLES

    private fun addSample(y: Float, t: Long) {
        if (sampleCount == SAMPLES) {
            sampleHead = (sampleHead + 1) % SAMPLES
            sampleCount--
        }
        val idx = index(sampleCount)
        sampleY[idx] = y
        sampleT[idx] = t
        sampleCount++
    }

    private companion object {
        const val SAMPLES = 16
        val NONE: List<InputCommand> = emptyList()
        val CW = listOf(InputCommand.ROT_CW)
        val CCW = listOf(InputCommand.ROT_CCW)
        val HARD = listOf(InputCommand.HARD)
    }
}

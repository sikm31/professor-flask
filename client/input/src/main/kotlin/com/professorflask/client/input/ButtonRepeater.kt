package com.professorflask.client.input

/** Auto-repeat timings in game ticks (60 ticks/s). */
data class RepeatConfig(
    val dasTicks: Int = 10,
    val arrTicks: Int = 4,
    val softTicks: Int = 4,
)

/**
 * Tick-based auto-repeat for buttons and gamepad. Touch gestures never use it.
 *
 * Driven by the game loop: call [press]/[release] on input events and [tick] exactly once per
 * simulation tick. [press] returns commands to emit immediately; [tick] returns repeats.
 * LEFT/RIGHT: first fire on press, then after DAS ticks, then every ARR ticks. If both are held,
 * the most recent wins; releasing it resumes the other with a fresh DAS and no immediate fire.
 * SOFT repeats every softTicks. ROT_CW/ROT_CCW/HARD fire once per press, never repeat.
 */
class ButtonRepeater(private val config: RepeatConfig = RepeatConfig()) {
    private val heldDirs = ArrayList<InputCommand>(2) // oldest first
    private var dirCounter = 0
    private var dirCharged = false
    private var softHeld = false
    private var softCounter = 0

    private val activeDir: InputCommand? get() = heldDirs.lastOrNull()

    fun press(cmd: InputCommand): List<InputCommand> {
        when (cmd) {
            InputCommand.LEFT, InputCommand.RIGHT -> {
                if (cmd in heldDirs) return emptyList() // key-repeat from OS
                heldDirs.add(cmd)
                resetDir()
            }
            InputCommand.SOFT -> {
                if (softHeld) return emptyList()
                softHeld = true
                softCounter = 0
            }
            else -> {}
        }
        return listOf(cmd)
    }

    fun release(cmd: InputCommand) {
        when (cmd) {
            InputCommand.LEFT, InputCommand.RIGHT -> {
                val wasActive = activeDir == cmd
                heldDirs.remove(cmd)
                if (wasActive) resetDir()
            }
            InputCommand.SOFT -> softHeld = false
            else -> {}
        }
    }

    /** Releases everything (focus loss, pause, piece spawn after HARD, etc.). */
    fun releaseAll() {
        heldDirs.clear()
        softHeld = false
        resetDir()
        softCounter = 0
    }

    fun tick(): List<InputCommand> {
        var out: ArrayList<InputCommand>? = null
        activeDir?.let { dir ->
            dirCounter++
            val threshold = if (dirCharged) config.arrTicks else config.dasTicks
            if (dirCounter >= threshold) {
                dirCounter = 0
                dirCharged = true
                out = ArrayList<InputCommand>(2).also { it.add(dir) }
            }
        }
        if (softHeld) {
            softCounter++
            if (softCounter >= config.softTicks) {
                softCounter = 0
                (out ?: ArrayList<InputCommand>(1).also { out = it }).add(InputCommand.SOFT)
            }
        }
        return out ?: emptyList()
    }

    private fun resetDir() {
        dirCounter = 0
        dirCharged = false
    }
}

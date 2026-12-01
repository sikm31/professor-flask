package com.professorflask.client.input

import android.view.KeyEvent

/** Maps gamepad / keyboard key codes to commands. Feed results to [ButtonRepeater]. */
object GamepadMapper {
    fun map(keyCode: Int): InputCommand? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT -> InputCommand.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> InputCommand.RIGHT
        KeyEvent.KEYCODE_DPAD_DOWN -> InputCommand.SOFT
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_A -> InputCommand.ROT_CW
        KeyEvent.KEYCODE_BUTTON_B -> InputCommand.ROT_CCW
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SPACE -> InputCommand.HARD
        else -> null
    }

    /** Returns true if the event was consumed. */
    fun handle(event: KeyEvent, repeater: ButtonRepeater, emit: (InputCommand) -> Unit): Boolean {
        val cmd = map(event.keyCode) ?: return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) repeater.press(cmd).forEach(emit)
            KeyEvent.ACTION_UP -> repeater.release(cmd)
        }
        return true
    }
}

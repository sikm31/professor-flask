package com.professorflask.client.ui.game

import com.professorflask.client.input.InputCommand
import com.professorflask.engine.Action

/** Maps a client input command to the engine action. */
fun InputCommand.toAction(): Action = when (this) {
    InputCommand.LEFT -> Action.LEFT
    InputCommand.RIGHT -> Action.RIGHT
    InputCommand.ROT_CW -> Action.ROT_CW
    InputCommand.ROT_CCW -> Action.ROT_CCW
    InputCommand.SOFT -> Action.SOFT
    InputCommand.HARD -> Action.HARD
}

package com.professorflask.client.ui.game

import com.professorflask.client.input.InputCommand
import com.professorflask.engine.Action
import kotlin.test.Test
import kotlin.test.assertEquals

class CommandMappingTest {
    @Test
    fun `every command maps to the action with the same name`() {
        assertEquals(InputCommand.entries.size, Action.entries.size)
        for (c in InputCommand.entries) assertEquals(Action.valueOf(c.name), c.toAction())
    }

    @Test
    fun `explicit mapping`() {
        assertEquals(Action.LEFT, InputCommand.LEFT.toAction())
        assertEquals(Action.RIGHT, InputCommand.RIGHT.toAction())
        assertEquals(Action.ROT_CW, InputCommand.ROT_CW.toAction())
        assertEquals(Action.ROT_CCW, InputCommand.ROT_CCW.toAction())
        assertEquals(Action.SOFT, InputCommand.SOFT.toAction())
        assertEquals(Action.HARD, InputCommand.HARD.toAction())
    }
}

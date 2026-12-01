package com.professorflask.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReplayTest {
    private val version = EngineConfig.ENGINE_VERSION

    private fun replayOf(inputs: List<TickInput>, endTick: Int, level: Int = 0, version: Int = this.version) =
        Replay(version, 42L, level, Speed.MED, inputs, endTick)

    /** A scripted input list that exercises all actions, several inputs per tick and gaps. */
    private fun script(endTick: Int): List<TickInput> {
        val actions = Action.entries
        val result = ArrayList<TickInput>()
        var t = 0
        var i = 0
        while (t < endTick) {
            result.add(TickInput(t, actions[i % actions.size]))
            if (i % 5 == 0 && t + 0 < endTick) result.add(TickInput(t, Action.LEFT))
            t += 7 + i % 11
            i++
        }
        return result
    }

    @Test
    fun directStepAndReplayGiveSameHashes() {
        val endTick = 1000
        val inputs = script(endTick)
        val engine = Engine.create(42L, 0, Speed.MED)
        val direct = ArrayList<Long>()
        while (engine.state.tick < endTick && engine.result == GameResult.InProgress) {
            val t = engine.state.tick
            engine.step(inputs.filter { it.tick == t }.map { it.action })
            if (engine.state.tick % 60 == 0) direct.add(engine.stateHash())
        }
        val r = replay(replayOf(inputs, endTick))
        assertEquals(direct, r.hashes)
        assertEquals(engine.stateHash(), r.finalHash)
        assertEquals(engine.state, r.finalState)
        assertEquals(engine.result, r.result)
        assertEquals(engine.state.stats, r.stats)
    }

    @Test
    fun hashesAreTakenEverySixtyTicks() {
        val r = replay(replayOf(emptyList(), 150))
        assertEquals(150, r.finalState.tick)
        assertEquals(2, r.hashes.size)
    }

    @Test
    fun replayIsRepeatable() {
        val rep = replayOf(script(600), 600)
        assertEquals(replay(rep), replay(rep))
    }

    @Test
    fun emptyReplayWithZeroEndTickDoesNothing() {
        val r = replay(replayOf(emptyList(), 0))
        assertEquals(0, r.finalState.tick)
        assertTrue(r.hashes.isEmpty())
        assertEquals(GameResult.InProgress, r.result)
    }

    @Test
    fun stopsEarlyWhenGameEnds() {
        // Hard drops into column 3 only: the spawn point is eventually blocked.
        val endTick = 5000
        val inputs = (0 until endTick).map { TickInput(it, Action.HARD) }
        val r = replay(replayOf(inputs, endTick, level = 20))
        assertEquals(GameResult.Lost, r.result)
        assertTrue(r.finalState.tick < endTick)
        assertEquals(r.finalState.tick / 60, r.hashes.size)
    }

    @Test
    fun rejectsWrongEngineVersion() {
        assertFailsWith<IllegalArgumentException> { replay(replayOf(emptyList(), 10, version = version + 1)) }
    }

    @Test
    fun rejectsNegativeEndTick() {
        assertFailsWith<IllegalArgumentException> { replay(replayOf(emptyList(), -1)) }
    }

    @Test
    fun rejectsNegativeInputTick() {
        assertFailsWith<IllegalArgumentException> { replay(replayOf(listOf(TickInput(-1, Action.LEFT)), 10)) }
    }

    @Test
    fun rejectsInputAtOrAfterEndTick() {
        assertFailsWith<IllegalArgumentException> { replay(replayOf(listOf(TickInput(10, Action.LEFT)), 10)) }
        assertFailsWith<IllegalArgumentException> { replay(replayOf(listOf(TickInput(11, Action.LEFT)), 10)) }
    }

    @Test
    fun rejectsDecreasingTicks() {
        val inputs = listOf(TickInput(5, Action.LEFT), TickInput(4, Action.RIGHT))
        assertFailsWith<IllegalArgumentException> { replay(replayOf(inputs, 10)) }
    }

    @Test
    fun acceptsSeveralInputsOnSameTick() {
        val inputs = listOf(TickInput(3, Action.LEFT), TickInput(3, Action.ROT_CW), TickInput(9, Action.RIGHT))
        assertEquals(10, replay(replayOf(inputs, 10)).finalState.tick)
    }
}

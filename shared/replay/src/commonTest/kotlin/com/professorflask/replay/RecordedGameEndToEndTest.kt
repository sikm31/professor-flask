package com.professorflask.replay

import com.professorflask.engine.Action
import com.professorflask.engine.Engine
import com.professorflask.engine.EngineConfig
import com.professorflask.engine.GameResult
import com.professorflask.engine.Replay
import com.professorflask.engine.Speed
import com.professorflask.engine.TickInput
import com.professorflask.engine.replay
import com.professorflask.rng.Rng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * End-to-end: a match played through the engine is recorded exactly like the client does it
 * (`GameViewModel.tick` / `GameViewModel.buildReplay` in `:client:ui`), saved with [ReplayFile.encode],
 * read back with [ReplayFile.decode] and replayed with `replay()`.
 *
 * Recording rule copied from the client: before every `step`, each action of the tick is stored as
 * `TickInput(engine.state.tick, action)`; `endTick` is `engine.state.tick` at the moment the replay is built
 * (so an abandoned game is a valid replay, and so is a finished one).
 */
class RecordedGameEndToEndTest {
    private class Recording(val replay: Replay, val hashes: List<Long>, val engine: Engine)

    /** Plays up to [maxTicks] ticks (or until the game ends) with pseudo-random inputs from a test-only [Rng]. */
    private fun play(seed: Long, level: Int, speed: Speed, maxTicks: Int, inputSeed: Long, hardEvery: Int = 40): Recording {
        val engine = Engine.create(seed, level, speed)
        val player = Rng(inputSeed)
        val recorded = ArrayList<TickInput>()
        val hashes = ArrayList<Long>()
        while (engine.state.tick < maxTicks && engine.result == GameResult.InProgress) {
            val tick = engine.state.tick
            val inputs = ArrayList<Action>()
            if (player.nextInt(6) == 0) inputs += Action.entries[player.nextInt(Action.entries.size - 1)]
            if (player.nextInt(hardEvery) == 0) inputs += Action.HARD
            for (a in inputs) recorded += TickInput(tick, a)
            engine.step(inputs)
            if (engine.state.tick % EngineConfig.HASH_INTERVAL_TICKS == 0) hashes += engine.stateHash()
        }
        val replay = Replay(EngineConfig.ENGINE_VERSION, seed, level, speed, recorded.toList(), engine.state.tick)
        return Recording(replay, hashes, engine)
    }

    private fun assertRoundTrip(rec: Recording) {
        val text = ReplayFile.encode(rec.replay)
        val decoded = ReplayFile.decode(text)
        assertEquals(rec.replay, decoded, "file round trip must preserve the replay")
        assertEquals(text, ReplayFile.encode(decoded), "encoding must be canonical")

        val result = replay(decoded)
        assertEquals(rec.engine.result, result.result)
        assertEquals(rec.engine.state.stats, result.stats)
        assertEquals(rec.engine.state, result.finalState)
        assertEquals(rec.engine.stateHash(), result.finalHash)
        assertEquals(rec.hashes, result.hashes)
    }

    @Test
    fun abandonedGameRecordedLikeTheClientReplaysToTheSameStateAndHashes() {
        val rec = play(seed = 1001L, level = 0, speed = Speed.LOW, maxTicks = 1500, inputSeed = 7L, hardEvery = 2000)
        assertTrue(rec.replay.inputs.isNotEmpty())
        assertEquals(GameResult.InProgress, rec.engine.result)
        assertTrue(rec.hashes.size >= 20, "a long game must produce periodic hashes")
        assertRoundTrip(rec)
    }

    @Test
    fun lostGameIsRecordedAndReplaysIdentically() {
        val rec = (1L..40L).map { play(it, level = 20, speed = Speed.HI, maxTicks = 40_000, inputSeed = it + 100, hardEvery = 10) }
            .firstOrNull { it.engine.result == GameResult.Lost }
        checkNotNull(rec) { "expected at least one lost game among the scanned seeds" }
        assertRoundTrip(rec)
    }

    @Test
    fun gameWithoutAnyInputIsAValidReplay() {
        val engine = Engine.create(5L, 0, Speed.LOW)
        val hashes = ArrayList<Long>()
        while (engine.state.tick < 300) {
            engine.step()
            if (engine.state.tick % EngineConfig.HASH_INTERVAL_TICKS == 0) hashes += engine.stateHash()
        }
        val replay = Replay(EngineConfig.ENGINE_VERSION, 5L, 0, Speed.LOW, emptyList(), engine.state.tick)
        assertRoundTrip(Recording(replay, hashes, engine))
    }

    @Test
    fun replayingTheSameDecodedFileTwiceGivesIdenticalResults() {
        val rec = play(seed = 77L, level = 12, speed = Speed.HI, maxTicks = 1200, inputSeed = 3L)
        val decoded = ReplayFile.decode(ReplayFile.encode(rec.replay))
        assertEquals(replay(decoded), replay(decoded))
    }
}

package com.professorflask.engine

import java.io.File
import kotlin.test.Test

/**
 * Manual generator of the golden files in `src/sharedTestResources/golden/`. It does nothing in a normal
 * build (`check`): it runs only when the environment variable `GOLDEN_GENERATE` is set.
 *
 * ```
 * GOLDEN_GENERATE=1 ./gradlew :shared:engine:jvmTest --tests '*GoldenGenerator*' --rerun
 * ```
 *
 * Run it only after an intended change of engine behaviour (and an `ENGINE_VERSION` bump),
 * then review the diff of the files: every changed hash must be explained.
 * Replays are produced by [GoldenBot] (greedy, deterministic); seeds are chosen by a fixed scan.
 */
class GoldenGenerator {
    private class Scenario(val name: String, val comment: String, val replay: Replay)

    @Test
    fun `regenerate golden files when GOLDEN_GENERATE is set`() {
        if (System.getenv("GOLDEN_GENERATE") == null) return
        val dir = File(System.getenv("GOLDEN_DIR") ?: "src/sharedTestResources/golden")
        dir.mkdirs()
        val scenarios = scenarios()
        dir.listFiles()?.forEach { it.delete() }
        for (s in scenarios) {
            File(dir, "${s.name}.txt").writeText(GoldenFile.record(s.replay).format(s.comment), Charsets.UTF_8)
        }
        File(dir, "index.txt").writeText(scenarios.joinToString("") { it.name + "\n" }, Charsets.UTF_8)
    }

    private fun scenarios(): List<Scenario> {
        val result = ArrayList<Scenario>()

        // Levels 0, 10, 20 on every speed (own 16 seeds per speed, so the games differ): take the game that lasts longest within 2 minutes.
        for (level in listOf(0, 10, 20)) {
            for (speed in Speed.entries) {
                val first = 1L + 16L * speed.ordinal
                val best = (first until first + 16L).map { GoldenBot.play(it, level, speed, MAX_PLAIN_TICKS) }
                    .maxByOrNull { it.endTick }!!
                result.add(Scenario("level${level}_${speed.name.lowercase()}", "bot game, level $level, ${speed.name}", best))
            }
        }

        // Long game with chains: among seeds 1..40 at level 16 MED take the longest chain, then the longest game.
        val chains = (1L..40L).map { GoldenBot.play(it, 16, Speed.MED, MAX_LONG_TICKS) }
            .maxWithOrNull(compareBy<Replay>({ GoldenFile.record(it).stats.maxChain }, { it.endTick }))!!
        check(GoldenFile.record(chains).stats.maxChain >= 3) { "no chain of 3+ found" }
        result.add(Scenario("long_chains", "long bot game, level 16, MED, several chain links", chains))

        // Defeat when the next capsule does not fit into the spawn cells: drop everything into the middle.
        val lostEngine = Engine.create(7L, 20, Speed.MED)
        val lostInputs = ArrayList<TickInput>()
        while (lostEngine.result == GameResult.InProgress && lostEngine.state.tick < MAX_LONG_TICKS) {
            val t = lostEngine.state.tick
            if (t % 5 == 0) {
                lostInputs.add(TickInput(t, Action.HARD))
                lostEngine.step(listOf(Action.HARD))
            } else {
                lostEngine.step()
            }
        }
        check(lostEngine.result == GameResult.Lost) { "scripted game did not end with a loss" }
        result.add(
            Scenario(
                "lost_at_spawn",
                "hard drops only, level 20, MED: the spawn point is blocked",
                Replay(EngineConfig.ENGINE_VERSION, 7L, 20, Speed.MED, lostInputs, lostEngine.state.tick),
            ),
        )

        // Win on level 20 (campaign speed HI): the first seed in 1..200 that the bot wins.
        val win = (1L..200L).asSequence().map { GoldenBot.play(it, 20, Speed.HI, MAX_LONG_TICKS) }
            .first { GoldenFile.record(it).result == GameResult.Won }
        result.add(Scenario("win_level20", "bot wins level 20, HI", win))
        return result
    }

    private companion object {
        const val MAX_PLAIN_TICKS = 7_200
        const val MAX_LONG_TICKS = 60 * 60 * 5
    }
}

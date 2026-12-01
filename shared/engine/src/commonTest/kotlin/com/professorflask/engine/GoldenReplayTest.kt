package com.professorflask.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Golden replays: the same files must give the same hashes and stats on JVM, Android host and Android device.
 * Regenerate them only deliberately, see `GoldenGenerator` (jvmTest).
 */
class GoldenReplayTest {
    private fun names(): List<String> =
        readTestResource("golden/index.txt").lines().map { it.trim() }.filter { it.isNotEmpty() }

    private fun load(name: String): GoldenFile = GoldenFile.parse(readTestResource("golden/$name.txt"))

    @Test
    fun everyGoldenReplayReproducesItsReferenceHashesAndStats() {
        val names = names()
        assertTrue(names.isNotEmpty(), "golden/index.txt is empty")
        for (name in names) {
            val golden = load(name)
            val actual = replay(golden.replay)
            assertEquals(golden.hashes.size, actual.hashes.size, "$name: number of hashes")
            for (i in golden.hashes.indices) {
                assertEquals(
                    GoldenFile.hex(golden.hashes[i]),
                    GoldenFile.hex(actual.hashes[i]),
                    "$name: hash at tick ${(i + 1) * EngineConfig.HASH_INTERVAL_TICKS}",
                )
            }
            assertEquals(GoldenFile.hex(golden.finalHash), GoldenFile.hex(actual.finalHash), "$name: final hash")
            assertEquals(golden.result, actual.result, "$name: result")
            assertEquals(golden.stats, actual.stats, "$name: stats")
        }
    }

    @Test
    fun goldenSetCoversLevels010And20OnEverySpeed() {
        val files = names().map { load(it) }
        for (level in listOf(0, 10, 20)) {
            for (speed in Speed.entries) {
                assertTrue(
                    files.any { it.replay.level == level && it.replay.speed == speed },
                    "no golden replay for level $level, $speed",
                )
            }
        }
    }

    @Test
    fun goldenSetContainsALossAtSpawnALevel20WinAndALongChainGame() {
        val files = names().associateWith { load(it) }
        assertTrue(files.values.any { it.result == GameResult.Lost }, "no lost game")
        assertTrue(
            files.values.any { it.result == GameResult.Won && it.replay.level == 20 },
            "no won game on level 20",
        )
        assertTrue(
            files.values.any { it.stats.maxChain >= 3 && it.stats.ticks >= 3_600 },
            "no long game with a chain of 3+",
        )
    }

    @Test
    fun goldenReplaysWereRecordedWithTheCurrentEngineVersion() {
        for (name in names()) {
            assertEquals(EngineConfig.ENGINE_VERSION, load(name).replay.engineVersion, "$name: engine version")
        }
    }

    @Test
    fun finalTickAndStatsOfAGoldenFileAgreeWithItsHeader() {
        for (name in names()) {
            val g = load(name)
            assertTrue(g.stats.ticks <= g.replay.endTick, "$name: ticks beyond end")
            assertEquals(g.stats.ticks / EngineConfig.HASH_INTERVAL_TICKS, g.hashes.size, "$name: hash count")
        }
    }
}

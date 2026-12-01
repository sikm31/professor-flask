package com.professorflask.benchmark

import android.content.Intent
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Level 20 with the golden replay `win_level20` (bot win, speed HI) played in real time by
 * `BenchmarkReplayActivity` of the `benchmark` build type. Frame timing is measured over the first
 * [WINDOW_MS] of play (about 4500 of the 10546 ticks, the densest part of the board).
 *
 * Acceptance (docs/decisions/stage-1.md): frameDurationCpuMs P95 <= 16, P99 <= 20; frameOverrunMs P99 <= 4.
 *
 * Run on a physical device (not an emulator):
 * `./gradlew :benchmark:connectedBenchmarkAndroidTest`
 */
@RunWith(AndroidJUnit4::class)
class Level20ReplayBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun level20Replay() = benchmarkRule.measureRepeated(
        packageName = "com.professorflask",
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        iterations = 5,
        startupMode = StartupMode.WARM,
    ) {
        pressHome()
        startActivityAndWait(Intent(REPLAY_ACTION).setPackage("com.professorflask"))
        Thread.sleep(WINDOW_MS)
    }

    private companion object {
        const val REPLAY_ACTION = "com.professorflask.benchmark.REPLAY"
        const val WINDOW_MS = 75_000L
    }
}

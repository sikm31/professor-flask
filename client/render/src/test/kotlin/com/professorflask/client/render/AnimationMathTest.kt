package com.professorflask.client.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimationMathTest {
    private val eps = 1e-5f

    @Test
    fun progressCombinesTickAndFraction() {
        assertEquals(0f, AnimationMath.progress(0, 0f, 20), eps)
        assertEquals(0.5f, AnimationMath.progress(9, 1f, 20), eps)
        assertEquals(0.525f, AnimationMath.progress(10, 0.5f, 20), eps)
        assertEquals(1f, AnimationMath.progress(20, 0f, 20), eps)
    }

    @Test
    fun progressIsClamped() {
        assertEquals(0f, AnimationMath.progress(-3, 0f, 20))
        assertEquals(1f, AnimationMath.progress(99, 0.9f, 20))
        assertEquals(1f, AnimationMath.progress(0, 0f, 0))
    }

    @Test
    fun slideInterpolatesLinearly() {
        assertEquals(3f, AnimationMath.slide(3f, 4f, 0, 0f, 3), eps)
        assertEquals(3.5f, AnimationMath.slide(3f, 4f, 1, 0.5f, 3), eps)
        assertEquals(4f, AnimationMath.slide(3f, 4f, 3, 0f, 3), eps)
        assertEquals(2f, AnimationMath.slide(3f, 2f, 5, 0f, 3), eps)
    }

    @Test
    fun fallStartsAtSourceEndsAtDestinationAndAcceleratesMonotonically() {
        assertEquals(5f, AnimationMath.fallRow(5, 8, 0, 0f, 4), eps)
        assertEquals(8f, AnimationMath.fallRow(5, 8, 12, 0f, 4), eps)
        var prev = 5f
        var prevStep = 0f
        for (e in 0 until 12) {
            val row = AnimationMath.fallRow(5, 8, e, 0.5f, 4)
            assertTrue(row >= prev)
            val step = row - prev
            if (e > 1) assertTrue(step >= prevStep - eps, "ease-in expected")
            prev = row
            prevStep = step
        }
    }

    @Test
    fun fallOfOneRowTakesFourTicks() {
        assertEquals(4, AnimationMath.fallDuration(14, 15, 4))
        assertEquals(15f, AnimationMath.fallRow(14, 15, 4, 0f, 4), eps)
        assertEquals(14.25f, AnimationMath.fallRow(14, 15, 2, 0f, 4), eps)
        assertEquals(0, AnimationMath.fallDuration(5, 5, 4))
        assertEquals(5f, AnimationMath.fallRow(5, 5, 0, 0f, 4), eps)
    }

    @Test
    fun clearBlinksThenShrinksAndFades() {
        // 20 ticks: blink for the first 8, shrink for the remaining 12.
        assertEquals(1f, AnimationMath.clearScale(AnimationMath.progress(7, 0.9f, 20)), eps)
        assertEquals(1f, AnimationMath.clearAlpha(0.4f), eps)
        assertEquals(0.75f, AnimationMath.clearScale(0.7f), eps)
        assertEquals(0.5f, AnimationMath.clearAlpha(0.7f), eps)
        assertEquals(0f, AnimationMath.clearScale(1f), eps)
        assertEquals(0f, AnimationMath.clearAlpha(1f), eps)
    }

    @Test
    fun clearGlowAlternatesDuringBlinkOnly() {
        assertEquals(0.85f, AnimationMath.clearGlow(0.0f))
        assertEquals(0.25f, AnimationMath.clearGlow(0.12f))
        assertEquals(0.85f, AnimationMath.clearGlow(0.25f))
        assertEquals(0f, AnimationMath.clearGlow(0.4f))
        assertEquals(0f, AnimationMath.clearGlow(0.8f))
    }

    @Test
    fun flashOnlyForChainsAndFadesOut() {
        assertEquals(0f, AnimationMath.flashAlpha(0f, 1))
        assertEquals(0.3f, AnimationMath.flashAlpha(0f, 2), eps)
        assertEquals(0.075f, AnimationMath.flashAlpha(0.5f, 2), eps)
        assertEquals(0f, AnimationMath.flashAlpha(1f, 3))
        assertTrue(AnimationMath.flashAlpha(0f, 3) > AnimationMath.flashAlpha(0f, 2))
        assertEquals(0.6f, AnimationMath.flashAlpha(0f, 9), eps)
    }

    @Test
    fun paramsRejectNonPositiveDurations() {
        assertFailsWith<IllegalArgumentException> { AnimationParams(clearTicks = 0) }
        assertFalse(AnimationParams().clearTicks != 20)
    }
}

package com.geolinkpinpoint.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CompassWrapDeltaTest {

    private companion object {
        private const val EPSILON = 1e-4f
    }

    // --- Basic shortest-path deltas ---

    @Test
    fun `no rotation yields zero delta`() {
        assertEquals(0f, compassWrapDelta(azimuth = 90f, previousTarget = 90f), EPSILON)
    }

    @Test
    fun `small clockwise rotation is positive`() {
        assertEquals(20f, compassWrapDelta(azimuth = 30f, previousTarget = 10f), EPSILON)
    }

    @Test
    fun `small counterclockwise rotation is negative`() {
        assertEquals(-20f, compassWrapDelta(azimuth = 10f, previousTarget = 30f), EPSILON)
    }

    // --- Wrap-around at the 0 slash 360 boundary ---

    @Test
    fun `crossing north clockwise takes short path`() {
        // 350 -> 10 should be +20, not -340
        assertEquals(20f, compassWrapDelta(azimuth = 10f, previousTarget = 350f), EPSILON)
    }

    @Test
    fun `crossing north counterclockwise takes short path`() {
        // 10 -> 350 should be -20, not +340
        assertEquals(-20f, compassWrapDelta(azimuth = 350f, previousTarget = 10f), EPSILON)
    }

    // --- Regression: unwrapped accumulator past 360 (Kotlin % keeps dividend sign) ---

    @Test
    fun `accumulator past one and a half clockwise turns still takes short path`() {
        // previousTarget = 710 (unwrapped, i.e. heading 350), new azimuth 10:
        // old signed % gave -340 (near-full backwards spin); correct delta is +20.
        assertEquals(20f, compassWrapDelta(azimuth = 10f, previousTarget = 710f), EPSILON)
    }

    @Test
    fun `accumulator many turns clockwise still takes short path`() {
        // previousTarget = 1795 (unwrapped, heading 355), new azimuth 5 -> +10
        assertEquals(10f, compassWrapDelta(azimuth = 5f, previousTarget = 1795f), EPSILON)
    }

    @Test
    fun `negative accumulator from counterclockwise turns still takes short path`() {
        // previousTarget = -350 (unwrapped, heading 10), new azimuth 350 -> -20
        assertEquals(-20f, compassWrapDelta(azimuth = 350f, previousTarget = -350f), EPSILON)
    }

    @Test
    fun `sustained clockwise rotation never produces a backwards spin`() {
        // Simulate a user turning in place clockwise in 30-degree steps for 5 full turns.
        var previousTarget = 0f
        var azimuth = 0f
        repeat(60) {
            azimuth = (azimuth + 30f) % 360f
            val delta = compassWrapDelta(azimuth, previousTarget)
            assertEquals(30f, delta, EPSILON)
            previousTarget += delta
        }
        assertEquals(1800f, previousTarget, EPSILON)
    }

    @Test
    fun `sustained counterclockwise rotation never produces a backwards spin`() {
        var previousTarget = 0f
        var azimuth = 0f
        repeat(60) {
            azimuth = (azimuth - 30f + 360f) % 360f
            val delta = compassWrapDelta(azimuth, previousTarget)
            assertEquals(-30f, delta, EPSILON)
            previousTarget += delta
        }
        assertEquals(-1800f, previousTarget, EPSILON)
    }

    @Test
    fun `exact half turn maps to minus 180`() {
        // 180 is ambiguous; the formula's range is [-180, 180) so it resolves to -180.
        assertEquals(-180f, compassWrapDelta(azimuth = 180f, previousTarget = 0f), EPSILON)
    }
}

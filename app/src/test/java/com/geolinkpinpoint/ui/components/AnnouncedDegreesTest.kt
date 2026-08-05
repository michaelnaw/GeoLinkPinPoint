package com.geolinkpinpoint.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class AnnouncedDegreesTest {

    private companion object {
        private const val EPSILON = 1e-4f
    }

    @Test
    fun `exact bucket value is unchanged`() {
        assertEquals(215f, announcedDegrees(215f), EPSILON)
    }

    @Test
    fun `rounds down within lower half of bucket`() {
        assertEquals(215f, announcedDegrees(217f), EPSILON)
    }

    @Test
    fun `rounds up within upper half of bucket`() {
        assertEquals(220f, announcedDegrees(218f), EPSILON)
    }

    @Test
    fun `jitter within one bucket produces identical announcement`() {
        // Hand-held jitter of +-2 degrees around 214 must not change the announced value.
        assertEquals(announcedDegrees(213f), announcedDegrees(215f), EPSILON)
        assertEquals(announcedDegrees(214f), announcedDegrees(216f), EPSILON)
    }

    @Test
    fun `zero maps to zero`() {
        assertEquals(0f, announcedDegrees(0f), EPSILON)
    }

    @Test
    fun `values near 360 wrap to zero`() {
        // 358 rounds to bucket 360, which must normalize to 0.
        assertEquals(0f, announcedDegrees(358f), EPSILON)
        assertEquals(0f, announcedDegrees(359.9f), EPSILON)
    }

    @Test
    fun `value just below wrap threshold stays at 355`() {
        assertEquals(355f, announcedDegrees(357f), EPSILON)
    }

    @Test
    fun `negative input normalizes into 0 to 360 range`() {
        // Defensive: a -3 degree heading buckets to -5, normalized to 355.
        assertEquals(355f, announcedDegrees(-3f), EPSILON)
        assertEquals(0f, announcedDegrees(-2f), EPSILON)
    }
}

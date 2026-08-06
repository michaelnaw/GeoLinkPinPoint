package com.geolinkpinpoint.sensor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrueHeadingTest {

    private companion object {
        private const val EPSILON = 1e-4f
    }

    @Test
    fun `zero declination returns azimuth unchanged`() {
        assertEquals(123.4f, trueHeading(magneticAzimuth = 123.4f, declinationDegrees = 0f), EPSILON)
    }

    @Test
    fun `positive east declination is added`() {
        // Israel-like declination of about +5.2 degrees east
        assertEquals(95.2f, trueHeading(magneticAzimuth = 90f, declinationDegrees = 5.2f), EPSILON)
    }

    @Test
    fun `negative west declination is subtracted`() {
        // US east coast style declination of about -12 degrees west
        assertEquals(78f, trueHeading(magneticAzimuth = 90f, declinationDegrees = -12f), EPSILON)
    }

    @Test
    fun `wraps above 360 back into range`() {
        // 358 + 5.2 = 363.2 -> 3.2
        assertEquals(3.2f, trueHeading(magneticAzimuth = 358f, declinationDegrees = 5.2f), EPSILON)
    }

    @Test
    fun `negative declination near north wraps to just under 360`() {
        // 2 - 5 = -3 -> 357
        assertEquals(357f, trueHeading(magneticAzimuth = 2f, declinationDegrees = -5f), EPSILON)
    }

    @Test
    fun `sum landing exactly on 360 normalizes to zero`() {
        assertEquals(0f, trueHeading(magneticAzimuth = 355f, declinationDegrees = 5f), EPSILON)
    }

    @Test
    fun `zero azimuth with negative declination wraps`() {
        assertEquals(348f, trueHeading(magneticAzimuth = 0f, declinationDegrees = -12f), EPSILON)
    }

    @Test
    fun `large declination magnitudes stay in range`() {
        // Near-pole declinations can exceed 20 degrees either way
        assertEquals(15f, trueHeading(magneticAzimuth = 350f, declinationDegrees = 25f), EPSILON)
        assertEquals(335f, trueHeading(magneticAzimuth = 0f, declinationDegrees = -25f), EPSILON)
    }

    @Test
    fun `result is always in zero inclusive to 360 exclusive`() {
        var azimuth = 0f
        while (azimuth < 360f) {
            for (declination in floatArrayOf(-30f, -5.2f, 0f, 5.2f, 30f)) {
                val result = trueHeading(azimuth, declination)
                assertTrue(
                    "trueHeading($azimuth, $declination) = $result out of range",
                    result >= 0f && result < 360f
                )
            }
            azimuth += 7.3f
        }
    }
}

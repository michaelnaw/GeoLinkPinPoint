package com.geolinkpinpoint.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeoPointStateCodecTest {

    @Test
    fun `round-trips a point without a label`() {
        val point = GeoPoint(32.0853, 34.7818)
        assertEquals(point, GeoPointStateCodec.decode(GeoPointStateCodec.encode(point)))
    }

    @Test
    fun `round-trips a point with a label`() {
        val point = GeoPoint(32.794, 34.9896, "Haifa")
        assertEquals(point, GeoPointStateCodec.decode(GeoPointStateCodec.encode(point)))
    }

    @Test
    fun `round-trips negative coordinates`() {
        val point = GeoPoint(-33.8688, -70.6693, "Somewhere South")
        assertEquals(point, GeoPointStateCodec.decode(GeoPointStateCodec.encode(point)))
    }

    @Test
    fun `round-trips a label containing commas`() {
        val point = GeoPoint(1.5, 2.5, "Cafe, Main St, Tel Aviv")
        assertEquals(point, GeoPointStateCodec.decode(GeoPointStateCodec.encode(point)))
    }

    @Test
    fun `round-trips boundary coordinates`() {
        val point = GeoPoint(-90.0, 180.0)
        assertEquals(point, GeoPointStateCodec.decode(GeoPointStateCodec.encode(point)))
    }

    @Test
    fun `encode of null point returns null`() {
        assertNull(GeoPointStateCodec.encode(null))
    }

    @Test
    fun `decode of null returns null`() {
        assertNull(GeoPointStateCodec.decode(null))
    }

    @Test
    fun `decode of garbage returns null`() {
        assertNull(GeoPointStateCodec.decode("not a point"))
        assertNull(GeoPointStateCodec.decode(""))
        assertNull(GeoPointStateCodec.decode("12.5"))
        assertNull(GeoPointStateCodec.decode("abc,def"))
    }

    @Test
    fun `decode of out-of-range coordinates returns null`() {
        assertNull(GeoPointStateCodec.decode("91.0,10.0"))
        assertNull(GeoPointStateCodec.decode("10.0,181.0"))
        assertNull(GeoPointStateCodec.decode("-90.1,0.0"))
    }
}

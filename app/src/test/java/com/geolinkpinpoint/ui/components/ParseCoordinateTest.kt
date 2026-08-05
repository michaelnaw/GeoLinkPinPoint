package com.geolinkpinpoint.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseCoordinateTest {

    // --- Standard dot-decimal input ---

    @Test
    fun `parses plain decimal value`() {
        assertEquals(32.0853, parseCoordinate("32.0853")!!, 0.0001)
    }

    @Test
    fun `parses negative decimal value`() {
        assertEquals(-33.8688, parseCoordinate("-33.8688")!!, 0.0001)
    }

    @Test
    fun `parses integer value without decimal point`() {
        assertEquals(45.0, parseCoordinate("45")!!, 0.0001)
    }

    // --- Comma decimal separator (comma-decimal locale keyboards) ---

    @Test
    fun `parses comma decimal separator as dot`() {
        assertEquals(32.0853, parseCoordinate("32,0853")!!, 0.0001)
    }

    @Test
    fun `parses negative value with comma decimal separator`() {
        assertEquals(-34.7818, parseCoordinate("-34,7818")!!, 0.0001)
    }

    // --- Whitespace tolerance ---

    @Test
    fun `trims surrounding whitespace`() {
        assertEquals(12.5, parseCoordinate("  12.5 ")!!, 0.0001)
    }

    @Test
    fun `trims whitespace around comma decimal value`() {
        assertEquals(12.5, parseCoordinate(" 12,5 ")!!, 0.0001)
    }

    // --- Invalid input returns null ---

    @Test
    fun `empty string returns null`() {
        assertNull(parseCoordinate(""))
    }

    @Test
    fun `blank string returns null`() {
        assertNull(parseCoordinate("   "))
    }

    @Test
    fun `non-numeric text returns null`() {
        assertNull(parseCoordinate("abc"))
    }

    @Test
    fun `lone minus sign returns null`() {
        assertNull(parseCoordinate("-"))
    }

    @Test
    fun `value with two decimal separators returns null`() {
        assertNull(parseCoordinate("12,345.67"))
    }
}

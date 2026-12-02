package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.ui.components.ColorHexUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorHexUtilsTest {

    @Test
    fun formatAndParseHex_roundTripsSixDigitColors() {
        assertEquals("#2563EB", ColorHexUtils.formatHex(0xFF2563EBL))
        assertEquals("#00A855", ColorHexUtils.formatHex(0xFF00A855L))

        assertEquals(0xFF2563EBL, ColorHexUtils.parseHex("#2563EB"))
        assertEquals(0xFF2563EBL, ColorHexUtils.parseHex("2563eb"))
        assertEquals(0xFF000000L, ColorHexUtils.parseHex("  #000000 "))
    }

    @Test
    fun parseHexAndSanitize_rejectInvalidInputsAndStripNonHex() {
        assertNull(ColorHexUtils.parseHex(""))
        assertNull(ColorHexUtils.parseHex("#12345"))
        assertNull(ColorHexUtils.parseHex("#1234567"))
        assertNull(ColorHexUtils.parseHex("#GGGGGG"))

        assertEquals("A1B2C3", ColorHexUtils.sanitizeHexInput("#a1g-b2!c3ff"))
        assertEquals("0F", ColorHexUtils.sanitizeHexInput("0f"))
    }
}

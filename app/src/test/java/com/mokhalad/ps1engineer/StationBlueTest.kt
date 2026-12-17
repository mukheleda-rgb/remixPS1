package com.mokhalad.ps1engineer

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StationBlueTest {
    @Test
    fun newDefaultDoesNotRenumberExistingThemes() {
        for (existing in 0..9) {
            assertEquals(existing, StationBlue.resolveTheme(existing, 11))
        }
        assertEquals(10, StationBlue.resolveTheme(10, 11))
        assertEquals(10, StationBlue.resolveTheme(-1, 11))
        assertEquals(10, StationBlue.resolveTheme(11, 11))
    }

    @Test
    fun lightModeAndLegacyPalettesDoNotReceiveTheGradient() {
        assertTrue(StationBlue.showGradient(10, dark = true))
        assertFalse(StationBlue.showGradient(10, dark = false))
        assertFalse(StationBlue.showGradient(1, dark = true))
    }

    @Test
    fun blueSurfacesMaintainContrastForTextAndAccent() {
        val surfaces = listOf(StationBlue.BACKGROUND, StationBlue.LOWER_EDGE, StationBlue.GLOW, StationBlue.PANEL)
        for (surface in surfaces) {
            assertTrue(contrast(0xFFFFFFFF, surface) >= 4.5)
            assertTrue(contrast(StationBlue.ACCENT, surface) >= 4.5)
        }
    }

    private fun contrast(first: Long, second: Long): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun luminance(color: Long): Double {
        fun linear(shift: Int): Double {
            val value = ((color shr shift) and 255).toDouble() / 255
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
    }
}

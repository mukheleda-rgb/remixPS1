package com.mokhalad.ps1engineer

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Blue reference-inspired theme. Append only: persisted palette indices must never shift. */
internal object StationBlue {
    const val THEME_INDEX = 10
    const val BACKGROUND = 0xFF0B1229
    const val LOWER_EDGE = 0xFF182744
    const val GLOW = 0xFF103A75
    const val PANEL = 0xFF192A47
    const val ACCENT = 0xFF8CC8FF
    const val SECOND = 0xFFAAD4FF

    fun resolveTheme(savedIndex: Int, paletteCount: Int): Int =
        savedIndex.takeIf { it in 0 until paletteCount } ?: THEME_INDEX

    fun showGradient(theme: Int, dark: Boolean): Boolean = theme == THEME_INDEX && dark
}

internal fun Modifier.stationBlueBackground(enabled: Boolean): Modifier =
    if (!enabled) this else drawWithCache {
        val base = Brush.verticalGradient(
            colors = listOf(Color(StationBlue.BACKGROUND), Color(StationBlue.LOWER_EDGE)),
            endY = size.height
        )
        val blue = Brush.radialGradient(
            colors = listOf(Color(StationBlue.GLOW), Color(StationBlue.GLOW).copy(alpha = 0f)),
            center = Offset(size.width * 0.92f, size.height * 0.33f),
            radius = (maxOf(size.width, size.height) * 0.70f).coerceAtLeast(1f)
        )
        onDrawBehind {
            drawRect(base)
            drawRect(blue)
        }
    }

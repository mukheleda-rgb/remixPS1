package com.mokhalad.ps1engineer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StationWallpaperTest {
    @Test fun missingOrUnknownChoiceKeepsTheFormerWallpaper() {
        assertNull(StationWallpaper.fromId(null))
        assertNull(StationWallpaper.fromId("unknown"))
    }

    @Test fun eachChoiceRoundTripsAndHasItsOwnPhoto() {
        for (wallpaper in StationWallpaper.entries) {
            assertEquals(wallpaper, StationWallpaper.fromId(wallpaper.id))
        }
        assertEquals(3, StationWallpaper.entries.map { it.asset }.toSet().size)
    }

    @Test fun wallpaperDimmingRespectsTextContrast() {
        assertEquals(.56f, wallpaperScrim(0f, dark = true), .0001f)
        assertEquals(.80f, wallpaperScrim(.45f, dark = false), .0001f)
        assertEquals(.85f, wallpaperScrim(.85f, dark = true), .0001f)
    }
}

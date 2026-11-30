package com.musicflow.app

import com.musicflow.app.domain.AppThemeMode
import com.musicflow.app.utilities.CatalogPresets
import com.musicflow.app.utilities.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicFlowUnitTest {

    @Test
    fun timeFormatter_formatsCorrectly() {
        assertEquals("0:00", TimeFormatter.formatDuration(0L))
        assertEquals("3:45", TimeFormatter.formatDuration(225_000L))
        assertEquals("1:01:05", TimeFormatter.formatDuration(3_665_000L))
    }

    @Test
    fun appThemeMode_resolvesDefault() {
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey("dark"))
        assertEquals(AppThemeMode.AMOLED, AppThemeMode.fromKey("amoled"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromKey("light"))
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromKey(null))
    }

    @Test
    fun catalogPresets_arePopulated() {
        assertTrue(CatalogPresets.homeFeeds.size >= 10)
        assertTrue(CatalogPresets.worldMusicCharts.size >= 10)
        assertTrue(CatalogPresets.videoCategories.size >= 10)
    }
}

package ru.lazarus.subi.feature.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Признак «настройки волны изменились, нужно перезапустить». */
class WaveSettingsTest {
    @Test
    fun `совпадение пресета и жанра означает что перезапуск не нужен`() {
        val state =
            MyWaveUiState(
                selectedPreset = WavePreset.MIX,
                activePreset = WavePreset.MIX,
                selectedGenre = "Rock",
                activeGenre = "Rock",
            )
        assertFalse(hasPendingChanges(state))
    }

    @Test
    fun `смена пресета или жанра требует перезапуска`() {
        assertTrue(
            hasPendingChanges(
                MyWaveUiState(
                    selectedPreset = WavePreset.MIX,
                    activePreset = WavePreset.FAVORITES,
                    selectedGenre = null,
                    activeGenre = null,
                ),
            ),
        )
        assertTrue(
            hasPendingChanges(
                MyWaveUiState(
                    selectedPreset = WavePreset.MIX,
                    activePreset = WavePreset.MIX,
                    selectedGenre = "Jazz",
                    activeGenre = null,
                ),
            ),
        )
    }
}

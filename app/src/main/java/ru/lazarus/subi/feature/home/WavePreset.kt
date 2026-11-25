package ru.lazarus.subi.feature.home

import androidx.annotation.StringRes
import ru.lazarus.subi.R

/** Варианты «Моей волны» — пункты выпадающего списка на главной. */
enum class WavePreset(
    @StringRes val labelRes: Int,
) {
    FAVORITES(R.string.wave_preset_favorites),
    RANDOM_ARTIST(R.string.wave_preset_random_artist),
    MIX(R.string.wave_preset_mix),
    THREE_PLUS_ONE(R.string.wave_preset_three_plus_one),
}

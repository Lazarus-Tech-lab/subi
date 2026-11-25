package ru.lazarus.subi.feature.home

/** Выбранные настройки волны отличаются от реально играющей очереди. */
internal fun hasPendingChanges(state: MyWaveUiState): Boolean = state.selectedPreset != state.activePreset ||
    state.selectedGenre != state.activeGenre

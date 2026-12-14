package ru.lazarus.subi.core.ui

import androidx.compose.runtime.compositionLocalOf

/** Текущий трек очереди плеера: id и играет ли он прямо сейчас. */
data class NowPlaying(
    val trackId: String?,
    val playing: Boolean,
)

/**
 * «Сейчас играет» для списков. Подставляется в корне приложения (`SubiRoot`)
 * и читается обложками треков ([TrackArt]/[AlbumArt]) — экраны не нужно
 * менять по одному, им достаточно передать `trackId` в обложку.
 */
val LocalNowPlaying = compositionLocalOf { NowPlaying(trackId = null, playing = false) }

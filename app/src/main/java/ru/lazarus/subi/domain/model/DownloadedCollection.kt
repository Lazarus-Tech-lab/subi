package ru.lazarus.subi.domain.model

/** Загруженная коллекция (альбом или плейлист) для раздела «Скачанное». */
data class DownloadedCollection(
    val id: String,
    val name: String,
    val coverArt: String?,
    val trackCount: Int,
    val isAlbum: Boolean,
)

package ru.lazarus.subi.core.util

import androidx.media3.extractor.DefaultExtractorsFactory

/**
 * Общая фабрика экстракторов для всех плееров приложения.
 *
 * Media3 по умолчанию не умеет перематывать потоки без таблицы кадров.
 * `AdtsExtractor` (ADTS AAC — в таком формате часть треков отдаёт сервер)
 * без флага `FLAG_ENABLE_CONSTANT_BITRATE_SEEKING` всегда выдаёт
 * `SeekMap.Unseekable(TIME_UNSET)`: плеер не знает длительность (в UI —
 * «--:--») и игнорирует `seekTo`. MP3 без Xing/VBRI-тега ведёт себя так же.
 *
 * Включаем приближённую перемотку по постоянному битрейту: длительность
 * считается из размера файла, позиция — по смещению в байтах. Работает,
 * пока размер известен (локальный файл, HTTP с `Content-Length`); для
 * потоков без размера поведение не меняется.
 */
object AudioExtractors {
    fun factory(): DefaultExtractorsFactory = DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)
}

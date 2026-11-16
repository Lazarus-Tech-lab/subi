package ru.lazarus.subi.data.subsonic

import retrofit2.http.GET

/**
 * Retrofit-интерфейс Subsonic API. Обёртка ответа и ошибки разбираются
 * [SubsonicConverterFactory] — методы возвращают только полезные поля.
 * Методы Фази 2 (каталог) добавляются сюда же.
 */
interface SubsonicApi {

    /** Проверка учётных данных и версии сервера. */
    @GET("ping")
    suspend fun ping(): PingPayload

    /** Список библиотек музыки (best-effort при входе). */
    @GET("getMusicFolders")
    suspend fun getMusicFolders(): MusicFoldersPayload
}

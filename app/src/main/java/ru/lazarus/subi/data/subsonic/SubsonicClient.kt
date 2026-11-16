package ru.lazarus.subi.data.subsonic

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import ru.lazarus.subi.core.util.ServerUrl

/**
 * Фабрика Retrofit-клиентов Subsonic.
 *
 * Клиент кэшируется по (serverUrl, username) и переиспользуется, пока
 * пароль не изменится: учётные данные у клиента фиксированные — ими
 * подписан [AuthInterceptor] (соль при этом новая на каждый запрос).
 * Базовый [OkHttpClient] общий — пул соединений и логирование (debug).
 */
@Singleton
class SubsonicClient @Inject constructor(
    private val baseClient: OkHttpClient,
    private val json: Json,
) {
    private val cache = LinkedHashMap<String, CachedClient>()

    fun api(serverUrl: String, username: String, password: String): SubsonicApi {
        val key = "$serverUrl|$username"
        synchronized(cache) {
            cache[key]?.let { cached ->
                if (cached.password == password) return cached.api
            }
            val api = Retrofit.Builder()
                .baseUrl(ServerUrl.restUrl(serverUrl))
                .client(
                    baseClient.newBuilder()
                        .addInterceptor(AuthInterceptor(username, password))
                        .build(),
                )
                .addConverterFactory(SubsonicConverterFactory.create(json))
                .build()
                .create(SubsonicApi::class.java)
            cache[key] = CachedClient(password, api)
            return api
        }
    }

    private class CachedClient(val password: String, val api: SubsonicApi)
}

package ru.lazarus.subi.data.repo

import ru.lazarus.subi.data.subsonic.SubsonicClientFactory
import ru.lazarus.subi.domain.repository.ServerStatusRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Проверка доступности сервера: `ping` сохранённой сессии. */
@Singleton
class ServerStatusRepositoryImpl
@Inject
constructor(
    private val clientFactory: SubsonicClientFactory,
) : ServerStatusRepository {
    // Любая ошибка (нет сессии, сеть, сервер ответил ошибкой) —
    // сервер недоступен; UI показывает баннер с кнопкой «Повторить»
    override suspend fun ping(): Boolean = runCatching { clientFactory.get()?.ping() != null }
        .getOrDefault(false)
}

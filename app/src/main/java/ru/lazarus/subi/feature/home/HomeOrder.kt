package ru.lazarus.subi.feature.home

/**
 * Порядок элементов главной с учётом новых ключей.
 *
 * Сохранённый порядок пользователя сохраняется, а элементы, которых в нём
 * ещё нет (добавленные в новой версии), вставляются на свои позиции
 * по умолчанию — иначе «Жанры» навсегда оказались бы внизу ленты.
 */
internal fun homeOrderWithDefaults(saved: List<String>): List<String> {
    if (saved.isEmpty()) return HOME_ORDER_DEFAULT
    val result = saved.toMutableList()
    HOME_ORDER_DEFAULT.forEachIndexed { index, key ->
        if (key in result) return@forEachIndexed
        val next = HOME_ORDER_DEFAULT.drop(index + 1).firstOrNull { it in result }
        if (next != null) {
            result.add(result.indexOf(next), key)
        } else {
            result.add(key)
        }
    }
    return result
}

package com.takeyourbrain.app.domain

/**
 * Плитки вкладки "Дела". У каждой свой ключ: так хранятся порядок и скрытые плитки.
 * Списки задач — "list:<id>", встроенные — "planner", "shopping", "focus".
 */
object TodoTiles {
    const val PLANNER = "planner"
    const val SHOPPING = "shopping"
    const val FOCUS = "focus"

    private const val LIST_PREFIX = "list:"

    fun list(id: Long) = "$LIST_PREFIX$id"

    /** id списка задач из ключа плитки, или null, если это не список. */
    fun listId(key: String): Long? = if (key.startsWith(LIST_PREFIX)) key.removePrefix(LIST_PREFIX).toLongOrNull() else null

    /** Все плитки в порядке по умолчанию: ежедневник, списки задач (по возрастанию id), покупки, фокус. */
    fun defaultOrder(listIds: List<Long>): List<String> = listOf(PLANNER) + listIds.sorted().map(::list) + SHOPPING + FOCUS

    /**
     * Итоговый порядок: сначала плитки в порядке, сохранённом пользователем ([saved]); плиток, которых больше нет
     * (удалённый список), — пропускаем; новых, которых в [saved] ещё нет (новый список), — добавляем в конец
     * в порядке [known].
     */
    fun arrange(saved: List<String>, known: List<String>): List<String> {
        val knownSet = known.toSet()
        val kept = saved.filter { it in knownSet }.distinct()
        return kept + known.filterNot { it in kept }
    }
}

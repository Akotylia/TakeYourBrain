package com.takeyourbrain.app.domain

/** Итог дня для серии (по ней растёт дерево). */
enum class DayStatus {
    CLEAN,   // правила соблюдены
    BROKEN,  // взят пропуск или время сверх лимита
    NEUTRAL, // правил не было или день не удалось посчитать — серию не продлевает и не обрывает
}

/** Серия: сколько дней подряд без превышения лимитов. Чистая логика, без Android. */
object Streak {
    /** Сколько минут сверх лимита прощаем: время считается с точностью до минуты. */
    const val TOLERANCE_MINUTES = 1

    /**
     * Итог дня. [limits] — лимиты приложений в этот день (минуты), [usageMs] — сколько ими пользовались,
     * [bankSpent] — сколько минут взято из банка (это честное время, не нарушение), [passes] — сколько взято пропусков.
     * [forgiveOver] — превышение не засчитываем (день обновления до 2.1): раньше время считалось неверно,
     * лимит не срабатывал, и человек не виноват. Такой день нейтральный.
     */
    fun dayStatus(
        hasRules: Boolean,
        limits: Map<String, Int>,
        usageMs: Map<String, Long>,
        bankSpent: Map<String, Int>,
        passes: Int,
        forgiveOver: Boolean = false,
    ): DayStatus {
        if (!hasRules) return DayStatus.NEUTRAL
        if (passes > 0) return DayStatus.BROKEN
        val over = limits.any { (pkg, limit) ->
            val usedMinutes = (usageMs[pkg] ?: 0L) / 60_000
            usedMinutes > limit + (bankSpent[pkg] ?: 0) + TOLERANCE_MINUTES
        }
        return when {
            !over -> DayStatus.CLEAN
            forgiveOver -> DayStatus.NEUTRAL
            else -> DayStatus.BROKEN
        }
    }

    /**
     * Серия, которую показываем: чистые дни подряд до вчера (нейтральные пропускаем) плюс сегодня,
     * если сегодня всё хорошо. Сегодня нарушили — серия прервалась, 0. [days] — прошедшие дни, от старых к новым.
     */
    fun current(days: List<DayStatus>, today: DayStatus): Int {
        if (today == DayStatus.BROKEN) return 0
        var count = if (today == DayStatus.CLEAN) 1 else 0
        for (status in days.asReversed()) {
            when (status) {
                DayStatus.CLEAN -> count++
                DayStatus.BROKEN -> return count
                DayStatus.NEUTRAL -> Unit
            }
        }
        return count
    }

    /** Лучшая серия за всю историю (вместе с сегодняшним днём). */
    fun best(days: List<DayStatus>, today: DayStatus): Int {
        var best = 0
        var run = 0
        for (status in days + today) {
            when (status) {
                DayStatus.CLEAN -> {
                    run++
                    best = maxOf(best, run)
                }
                DayStatus.BROKEN -> run = 0
                DayStatus.NEUTRAL -> Unit
            }
        }
        return best
    }
}

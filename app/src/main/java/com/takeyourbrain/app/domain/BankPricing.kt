package com.takeyourbrain.app.domain

/** Расчёты банка времени. С 2.1 банк включает сам пользователь (на сегодня), дальше он тратится минута за минутой. */
object BankPricing {
    /** Итог для приложения: время для проверки лимита и сколько минут банка уже ушло сегодня. */
    data class Spending(val checkedMs: Long, val spentMinutes: Int)

    /**
     * Банк на сегодня включён. За день использовано [usageMs], лимит [limitMs] (null — лимита нет),
     * в банке на сегодня [bankMinutes]. Лимит "кончается" на лимит + банк, поэтому для проверки
     * время уменьшаем на весь банк (может стать меньше нуля — так предупреждение "осталось N мин" считается
     * от лимита + банка). Потрачено — время сверх лимита, начатая минута считается целой.
     *
     * [baseMs] — с какого времени за день считать траты. Если до включения банка человек уже пересидел лимит
     * (брал пропуск на 10 минут), это время из банка не вычитаем.
     */
    fun spend(usageMs: Long, limitMs: Long?, bankMinutes: Int, baseMs: Long = 0L): Spending {
        if (limitMs == null || bankMinutes <= 0) return Spending(usageMs, 0)
        val bankMs = bankMinutes * 60_000L
        val startMs = maxOf(limitMs, baseMs)
        val overMs = (usageMs - startMs).coerceIn(0L, bankMs)
        return Spending(
            checkedMs = usageMs - bankMs - (startMs - limitMs),
            spentMinutes = ((overMs + 59_999) / 60_000).toInt()
        )
    }

    /**
     * Сколько минут добавить в банк за прошедший день: сэкономленное время ([earnableMinutes] минус
     * использованное), но так, чтобы баланс не превысил потолок [cap].
     */
    fun dailyEarning(earnableMinutes: Int, usedMs: Long, balance: Int, cap: Int): Int {
        val usedMinutes = ((usedMs + 59_999) / 60_000).toInt() // неполная минута считается использованной
        val saved = (earnableMinutes - usedMinutes).coerceAtLeast(0)
        return saved.coerceAtMost((cap - balance).coerceAtLeast(0))
    }
}

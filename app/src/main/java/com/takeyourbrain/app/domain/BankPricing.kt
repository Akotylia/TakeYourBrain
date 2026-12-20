package com.takeyourbrain.app.domain

/** Расчёты банка времени. С 2.0 банк тратится сам, минута за минуту, — цен ×2/×3 больше нет. */
object BankPricing {
    /** Итог для приложения: время для проверки лимита и сколько минут банка уже ушло сегодня. */
    data class AutoSpend(val checkedMs: Long, val spentMinutes: Int)

    /**
     * Банк тратится сам. За день использовано [usageMs], лимит [limitMs] (null — лимита нет),
     * в банке на сегодня [bankMinutes]. Лимит "кончается" на лимит + банк, поэтому для проверки
     * время уменьшаем на весь банк (может стать меньше нуля — так предупреждение "осталось N мин" считается
     * от лимита + банка). Потрачено — время сверх лимита, начатая минута считается целой.
     */
    fun autoSpend(usageMs: Long, limitMs: Long?, bankMinutes: Int): AutoSpend {
        if (limitMs == null || bankMinutes <= 0) return AutoSpend(usageMs, 0)
        val bankMs = bankMinutes * 60_000L
        val overMs = (usageMs - limitMs).coerceIn(0L, bankMs)
        return AutoSpend(
            checkedMs = usageMs - bankMs,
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

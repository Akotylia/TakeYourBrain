package com.takeyourbrain.app.domain

/**
 * Дерево вместо огонька: растёт по дню за каждый день без превышений. Семь дней подряд — дерево выросло
 * и приносит монеты, дальше растёт новое. Сорвались — дерево погибает, всё с начала. Чистая логика, без Android.
 */
object Tree {
    /** За столько чистых дней подряд дерево вырастает. */
    const val GROW_DAYS = 7

    /** Монет за выросшее дерево. */
    const val COINS_PER_TREE = 25

    /** Цена часа в банк (не выше потолка банка). */
    const val BANK_HOUR_PRICE = 25
    const val BANK_HOUR_MINUTES = 60

    /** Цена Pro за монеты и на сколько дней (обмен появится вместе с оплатой). */
    const val PRO_PRICE = 100
    const val PRO_DAYS = 14

    /**
     * Сколько дней растёт серия деревьев: чистые дни подряд до вчера (сегодня ещё не кончился).
     * Сегодня сорвались — дерево погибло сразу, 0. [past] — прошедшие дни, от старых к новым.
     */
    fun growth(past: List<DayStatus>, today: DayStatus): Int =
        if (today == DayStatus.BROKEN) 0 else Streak.current(past, DayStatus.NEUTRAL)

    /** Стадия рисунка 0..7: 7 — дерево выросло (пока не прошёл следующий чистый день). */
    fun stage(growth: Int): Int = if (growth > 0 && growth % GROW_DAYS == 0) GROW_DAYS else growth % GROW_DAYS

    /** Серия оборвалась (выросло меньше, чем уже наградили) — награды считаем заново. */
    fun rewardedAfter(growth: Int, rewarded: Int): Int = if (growth < rewarded * GROW_DAYS) 0 else rewarded

    /** Сколько новых деревьев выросло и ещё не принесло монет. */
    fun newTrees(growth: Int, rewarded: Int): Int = growth / GROW_DAYS - rewardedAfter(growth, rewarded)
}

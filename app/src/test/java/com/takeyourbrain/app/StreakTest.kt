package com.takeyourbrain.app

import com.takeyourbrain.app.domain.DayStatus.BROKEN
import com.takeyourbrain.app.domain.DayStatus.CLEAN
import com.takeyourbrain.app.domain.DayStatus.NEUTRAL
import com.takeyourbrain.app.domain.Streak
import org.junit.Assert.assertEquals
import org.junit.Test

/** Серия-"огонёк": итог дня и подсчёт дней подряд. */
class StreakTest {

    private val min = 60_000L

    @Test
    fun dayWithinLimitsIsClean() {
        val status = Streak.dayStatus(true, mapOf("yt" to 45), mapOf("yt" to 45 * min), emptyMap(), passes = 0)
        assertEquals(CLEAN, status)
    }

    /** День обновления до 2.1: превышение прощаем, но взятый пропуск — нет. */
    @Test
    fun updateDayIsForgiven() {
        val usage = mapOf("yt" to 90 * min)
        assertEquals(NEUTRAL, Streak.dayStatus(true, mapOf("yt" to 45), usage, emptyMap(), passes = 0, forgiveOver = true))
        assertEquals(BROKEN, Streak.dayStatus(true, mapOf("yt" to 45), usage, emptyMap(), passes = 1, forgiveOver = true))
        // Банк сегодня потрачен весь, до последней минуты — день чистый и без прощения
        assertEquals(CLEAN, Streak.dayStatus(true, mapOf("yt" to 45), usage, mapOf("yt" to 45), passes = 0))
    }

    @Test
    fun overLimitBreaks_butBankTimeIsAllowed() {
        val usage = mapOf("yt" to 60 * min)
        assertEquals(BROKEN, Streak.dayStatus(true, mapOf("yt" to 45), usage, emptyMap(), passes = 0))
        // 15 минут куплены из банка — это честно
        assertEquals(CLEAN, Streak.dayStatus(true, mapOf("yt" to 45), usage, mapOf("yt" to 15), passes = 0))
        // Минуту сверх прощаем (неточность подсчёта)
        assertEquals(CLEAN, Streak.dayStatus(true, mapOf("yt" to 45), mapOf("yt" to 46 * min), emptyMap(), passes = 0))
    }

    @Test
    fun passBreaks_noRulesIsNeutral() {
        assertEquals(BROKEN, Streak.dayStatus(true, emptyMap(), emptyMap(), emptyMap(), passes = 1))
        assertEquals(NEUTRAL, Streak.dayStatus(false, emptyMap(), emptyMap(), emptyMap(), passes = 0))
    }

    @Test
    fun currentCountsBackFromToday() {
        val days = listOf(CLEAN, BROKEN, CLEAN, NEUTRAL, CLEAN)
        assertEquals(3, Streak.current(days, today = CLEAN)) // сегодня + 2 чистых дня, нейтральный пропущен
        assertEquals(2, Streak.current(days, today = NEUTRAL))
        assertEquals(0, Streak.current(days, today = BROKEN)) // сегодня нарушили — серия прервалась
    }

    @Test
    fun bestIsLongestRun() {
        val days = listOf(CLEAN, CLEAN, CLEAN, BROKEN, CLEAN)
        assertEquals(3, Streak.best(days, today = CLEAN))
        assertEquals(4, Streak.best(listOf(CLEAN, CLEAN, NEUTRAL, CLEAN), today = CLEAN))
    }
}

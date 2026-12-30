package com.takeyourbrain.app

import com.takeyourbrain.app.data.db.AppRule
import com.takeyourbrain.app.data.db.RuleWithIntervals
import com.takeyourbrain.app.data.db.ScheduleInterval
import com.takeyourbrain.app.data.db.ScheduleMode
import com.takeyourbrain.app.data.db.daysToMask
import com.takeyourbrain.app.domain.BankPricing
import com.takeyourbrain.app.domain.BlockReason
import com.takeyourbrain.app.domain.RuleEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Лимит будни/выходные, ожидание снятия полной блокировки, цены и начисление банка. */
class RulesV2Test {

    private val zone: ZoneId = ZoneOffset.UTC

    // 27 октября 2026 — вторник, 31 октября — суббота
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 10, day, hour, minute)

    private fun ms(time: LocalDateTime) = time.atZone(zone).toInstant().toEpochMilli()

    private fun rule(
        weekday: Int? = null,
        weekend: Int? = null,
        fullBlock: Boolean = false,
        offAt: Long? = null,
        mode: ScheduleMode = ScheduleMode.NONE,
        intervals: List<ScheduleInterval> = emptyList(),
    ) = RuleWithIntervals(AppRule("pkg", fullBlock, weekday, weekend, mode, offAt), intervals)

    private fun interval(start: Int, end: Int) =
        ScheduleInterval(packageName = "pkg", startMinute = start, endMinute = end, daysMask = daysToMask(DayOfWeek.entries.toSet()))

    @Test
    fun weekdayAndWeekendLimitsAreSeparate() {
        val r = rule(weekday = 30, weekend = 120)
        val used = 60 * 60_000L
        // Вторник: лимит 30 мин — блок
        assertEquals(BlockReason.LimitReached(30), RuleEvaluator.evaluate(r, used, at(27, 12), zone)!!.reason)
        // Суббота: лимит 2 ч — ещё можно
        assertNull(RuleEvaluator.evaluate(r, used, at(31, 12), zone))
    }

    @Test
    fun noWeekendLimitMeansFreeOnWeekend() {
        val r = rule(weekday = 30, weekend = null)
        assertNull(RuleEvaluator.evaluate(r, 5 * 60 * 60_000L, at(31, 12), zone))
    }

    @Test
    fun fullBlockStaysUntilWaitEnds() {
        val r = rule(fullBlock = true, offAt = ms(at(27, 12, 10)), weekday = 600)
        // В 12:05 ещё блок, и показываем время снятия
        val decision = RuleEvaluator.evaluate(r, 0, at(27, 12, 5), zone)!!
        assertEquals(BlockReason.FullBlock, decision.reason)
        assertEquals(at(27, 12, 10), decision.unlockAt)
        // В 12:10 ожидание прошло — полная блокировка больше не действует
        assertNull(RuleEvaluator.evaluate(r, 0, at(27, 12, 10), zone))
    }

    @Test
    fun fullBlockWinsOverLongerReasons() {
        // Полная блокировка снимется через 5 минут, а лимит держит до полуночи — всё равно показываем полную
        val r = rule(fullBlock = true, offAt = ms(at(27, 12, 10)), weekday = 10)
        val decision = RuleEvaluator.evaluate(r, 60 * 60_000L, at(27, 12, 5), zone)!!
        assertEquals(BlockReason.FullBlock, decision.reason)
    }

    @Test
    fun bankIsSpentAfterLimit() {
        val limit = 30 * 60_000L
        // До лимита банк не тратится; до блокировки (лимит + банк) остаётся 80 мин
        val before = BankPricing.spend(10 * 60_000L, limit, 60)
        assertEquals(0, before.spentMinutes)
        assertEquals(80 * 60_000L, limit - before.checkedMs)
        // 30 мин 10 с при лимите 30 — начатая минута из банка
        val over = BankPricing.spend(30 * 60_000L + 10_000L, limit, 60)
        assertEquals(1, over.spentMinutes)
        assertTrue(over.checkedMs < limit) // ещё не блокируем
        // Лимит 30 + банк 60: на 90-й минуте блокировка, потрачено ровно 60
        val end = BankPricing.spend(90 * 60_000L, limit, 60)
        assertEquals(60, end.spentMinutes)
        assertEquals(limit, end.checkedMs)
        // Банк пуст или лимита нет — всё как раньше
        assertEquals(BankPricing.Spending(45 * 60_000L, 0), BankPricing.spend(45 * 60_000L, limit, 0))
        assertEquals(BankPricing.Spending(45 * 60_000L, 0), BankPricing.spend(45 * 60_000L, null, 60))
    }

    /** Лимит 30, по пропуску просидели до 40-й минуты и включили банк 60 мин: эти 10 минут из банка не берём. */
    @Test
    fun timeBeforeOpeningBankIsNotCharged() {
        val limit = 30 * 60_000L
        val base = 40 * 60_000L
        assertEquals(0, BankPricing.spend(base, limit, 60, base).spentMinutes)
        assertEquals(15, BankPricing.spend(55 * 60_000L, limit, 60, base).spentMinutes)
        val end = BankPricing.spend(100 * 60_000L, limit, 60, base)
        assertEquals(60, end.spentMinutes)
        assertEquals(limit, end.checkedMs) // банк кончился — пора блокировать
        // Включили банк заранее, до лимита: траты всё равно начинаются с лимита
        assertEquals(5, BankPricing.spend(35 * 60_000L, limit, 60, 10 * 60_000L).spentMinutes)
    }

    @Test
    fun earningRespectsCapAndRoundsUsageUp() {
        // Лимит 30, использовано 10 мин 30 с (= 11 мин) — сэкономлено 19
        assertEquals(19, BankPricing.dailyEarning(30, 10 * 60_000L + 30_000L, balance = 0, cap = 180))
        // Баланс 170 из 180 — влезает только 10
        assertEquals(10, BankPricing.dailyEarning(30, 0, balance = 170, cap = 180))
        // Перерасход — ничего
        assertEquals(0, BankPricing.dailyEarning(30, 45 * 60_000L, balance = 0, cap = 180))
    }

    @Test
    fun earnableMinutesLimitedBySchedule() {
        val tuesday = LocalDate.of(2026, 10, 27)
        // Разрешено только 18:00–19:00, лимит 2 ч — сэкономить можно не больше часа
        val allowHour = rule(weekday = 120, mode = ScheduleMode.ALLOW_ONLY, intervals = listOf(interval(18 * 60, 19 * 60)))
        assertEquals(60, RuleEvaluator.earnableMinutes(allowHour, tuesday))
        // Без лимита и при полной блокировке банк не копится
        assertNull(RuleEvaluator.earnableMinutes(rule(), tuesday))
        assertNull(RuleEvaluator.earnableMinutes(rule(weekday = 30, fullBlock = true), tuesday))
        // Лимит только в будни: в субботу не копится
        assertNull(RuleEvaluator.earnableMinutes(rule(weekday = 30), LocalDate.of(2026, 10, 31)))
        assertEquals(30, RuleEvaluator.earnableMinutes(rule(weekday = 30), tuesday))
    }
}

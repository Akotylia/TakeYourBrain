package com.takeyourbrain.app

import com.takeyourbrain.app.data.db.AppRule
import com.takeyourbrain.app.data.db.RuleWithIntervals
import com.takeyourbrain.app.data.db.ScheduleInterval
import com.takeyourbrain.app.data.db.ScheduleMode
import com.takeyourbrain.app.data.db.daysToMask
import com.takeyourbrain.app.domain.RuleEvaluator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** "Ч/б режим": лимит и расписание обесцвечивают экран, полная блокировка блокирует. */
class GrayscaleRuleTest {

    private val zone = ZoneOffset.UTC
    private val noon = LocalDateTime.of(2026, 10, 27, 12, 0) // вторник
    private val hour = 60 * 60_000L

    private fun rule(gray: Boolean, mode: ScheduleMode = ScheduleMode.NONE, fullBlock: Boolean = false) = RuleWithIntervals(
        AppRule("pkg", fullBlock, 30, 30, mode, grayscaleMode = gray),
        if (mode == ScheduleMode.NONE) emptyList() else listOf(
            // 10:00–14:00 каждый день
            ScheduleInterval(packageName = "pkg", startMinute = 600, endMinute = 840, daysMask = daysToMask(DayOfWeek.entries.toSet()))
        ),
    )

    private fun grayOnly(r: RuleWithIntervals, usedMs: Long) =
        RuleEvaluator.isGrayscaleOnly(r, RuleEvaluator.evaluateAll(r, usedMs, noon, zone))

    @Test
    fun limitWithGrayscaleDoesNotBlock() {
        assertTrue(grayOnly(rule(gray = true), hour))
    }

    @Test
    fun withoutOptionLimitBlocks() {
        assertFalse(grayOnly(rule(gray = false), hour))
    }

    @Test
    fun underLimitNothingHappens() {
        assertFalse(grayOnly(rule(gray = true), 0L))
    }

    @Test
    fun scheduleAlsoTurnsGray() {
        // Внутри "заблокировано" (10:00–14:00) — тоже ч/б, и вместе с лимитом, и без него
        assertTrue(grayOnly(rule(gray = true, mode = ScheduleMode.BLOCK_DURING), hour))
        assertTrue(grayOnly(rule(gray = true, mode = ScheduleMode.BLOCK_DURING), 0L))
    }

    @Test
    fun withoutOptionScheduleBlocks() {
        assertFalse(grayOnly(rule(gray = false, mode = ScheduleMode.BLOCK_DURING), 0L))
    }

    @Test
    fun fullBlockStillBlocks() {
        assertFalse(grayOnly(rule(gray = true, fullBlock = true), hour))
    }

    @Test
    fun grayscaleRuleEarnsNothingForBank() {
        assertNull(RuleEvaluator.earnableMinutes(rule(gray = true), LocalDate.of(2026, 10, 27)))
    }
}

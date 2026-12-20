package com.takeyourbrain.app.domain

import com.takeyourbrain.app.data.db.PlannerItem
import com.takeyourbrain.app.data.db.PlannerMark
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Дело ежедневника в конкретный день. */
data class PlannerEntry(val item: PlannerItem, val day: LocalDate, val done: Boolean)

/** Ближайшее напоминание: какое дело, в какой день и когда звонить. */
data class PlannerReminder(val item: PlannerItem, val day: LocalDate, val at: LocalDateTime)

/** Чистая логика ежедневника (без Android, покрыта тестами). */
object Planner {

    /** Есть ли дело в этот день (без учёта "убрано только из этого дня"). */
    fun occursOn(item: PlannerItem, day: LocalDate): Boolean {
        val d = day.toEpochDay()
        if (item.repeatMask == 0) return d == item.day
        if (d < item.day) return false
        if (item.endDay != null && d > item.endDay) return false
        return item.repeatMask and (1 shl (day.dayOfWeek.value - 1)) != 0
    }

    /**
     * Дела дня по порядку: сначала со временем (по времени), потом без времени (в порядке добавления).
     * Убранные из этого дня не показываются.
     */
    fun entriesFor(items: List<PlannerItem>, marks: List<PlannerMark>, day: LocalDate): List<PlannerEntry> {
        val d = day.toEpochDay()
        val dayMarks = marks.filter { it.day == d }.associateBy { it.itemId }
        return items
            .filter { occursOn(it, day) && dayMarks[it.id]?.skipped != true }
            .sortedWith(compareBy<PlannerItem> { it.minuteOfDay ?: Int.MAX_VALUE }.thenBy { it.createdAt }.thenBy { it.id })
            .map { PlannerEntry(it, day, done = dayMarks[it.id]?.skipped == false) }
    }

    /**
     * Самое раннее напоминание строго после [after] в ближайшие [horizonDays] дней. Выполненные и убранные
     * в этот день не напоминают.
     */
    fun nextReminder(
        items: List<PlannerItem>,
        marks: List<PlannerMark>,
        after: LocalDateTime,
        horizonDays: Int = 8,
    ): PlannerReminder? {
        val withReminder = items.filter { it.remind && it.remindMinute != null }
        if (withReminder.isEmpty()) return null
        val marked = marks.map { it.itemId to it.day }.toSet()
        var best: PlannerReminder? = null
        for (offset in 0..horizonDays) {
            val day = after.toLocalDate().plusDays(offset.toLong())
            for (item in withReminder) {
                if (!occursOn(item, day) || (item.id to day.toEpochDay()) in marked) continue
                val at = day.atTime(LocalTime.of(item.remindMinute!! / 60, item.remindMinute % 60))
                if (at.isAfter(after) && (best == null || at.isBefore(best.at))) best = PlannerReminder(item, day, at)
            }
            if (best != null) return best // в более поздние дни раньше не будет
        }
        return null
    }

    /** Напоминания, время которых в промежутке (from; to] — их нужно показать сейчас. */
    fun dueReminders(
        items: List<PlannerItem>,
        marks: List<PlannerMark>,
        from: LocalDateTime,
        to: LocalDateTime,
    ): List<PlannerReminder> {
        val due = mutableListOf<PlannerReminder>()
        var cursor = from
        while (true) {
            val next = nextReminder(items, marks, cursor, horizonDays = 1) ?: break
            if (next.at.isAfter(to)) break
            // Несколько дел на одну минуту: берём все
            due += items.filter { it.remind && it.remindMinute == next.item.remindMinute }
                .filter { occursOn(it, next.day) && marks.none { m -> m.itemId == it.id && m.day == next.day.toEpochDay() } }
                .map { PlannerReminder(it, next.day, next.at) }
            cursor = next.at
        }
        return due.distinctBy { it.item.id to it.day }
    }

    /** Маска одного дня недели (для "повторять" по умолчанию — тот день, на который добавляем). */
    fun maskOf(day: LocalDate): Int = 1 shl (day.dayOfWeek.value - 1)
}

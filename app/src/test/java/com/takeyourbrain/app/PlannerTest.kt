package com.takeyourbrain.app

import com.takeyourbrain.app.data.db.PlannerItem
import com.takeyourbrain.app.data.db.PlannerMark
import com.takeyourbrain.app.domain.Planner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PlannerTest {

    // 2026-12-21 — понедельник
    private val mon = LocalDate.of(2026, 12, 21)
    private val weekdays = 0b0011111 // пн–пт

    private fun item(id: Long, day: LocalDate = mon, minute: Int? = null, mask: Int = 0, end: LocalDate? = null,
                     remind: Int? = null) =
        PlannerItem(id = id, title = "#$id", day = day.toEpochDay(), minuteOfDay = minute, repeatMask = mask,
            endDay = end?.toEpochDay(), remind = remind != null, remindMinute = remind, createdAt = id)

    @Test
    fun `разовое дело только в свой день`() {
        val once = item(1)
        assertTrue(Planner.occursOn(once, mon))
        assertFalse(Planner.occursOn(once, mon.plusDays(1)))
    }

    @Test
    fun `повтор по будням, не раньше начала и не позже конца`() {
        val gym = item(1, day = mon.plusDays(1), mask = weekdays, end = mon.plusDays(10))
        assertFalse(Planner.occursOn(gym, mon))              // до начала
        assertTrue(Planner.occursOn(gym, mon.plusDays(1)))   // вт
        assertFalse(Planner.occursOn(gym, mon.plusDays(5)))  // сб
        assertTrue(Planner.occursOn(gym, mon.plusDays(10)))  // чт, последний день
        assertFalse(Planner.occursOn(gym, mon.plusDays(11))) // после конца
    }

    @Test
    fun `порядок дня - по времени, без времени в конце, отметки и пропуски`() {
        val items = listOf(item(1), item(2, minute = 18 * 60), item(3, minute = 9 * 60), item(4))
        val marks = listOf(
            PlannerMark(2, mon.toEpochDay(), skipped = false, at = 0), // выполнено
            PlannerMark(4, mon.toEpochDay(), skipped = true, at = 0),  // убрано из дня
        )
        val day = Planner.entriesFor(items, marks, mon)
        assertEquals(listOf(3L, 2L, 1L), day.map { it.item.id })
        assertEquals(listOf(false, true, false), day.map { it.done })
    }

    @Test
    fun `ближайшее напоминание пропускает выполненные и прошедшие`() {
        val items = listOf(item(1, mask = 0b1111111, remind = 8 * 60), item(2, remind = 12 * 60))
        val marks = listOf(PlannerMark(2, mon.toEpochDay(), at = 0))
        // Понедельник 10:00: 8:00 уже прошло, дело 2 выполнено → вторник 8:00
        val next = Planner.nextReminder(items, marks, mon.atTime(10, 0))
        assertEquals(LocalDateTime.of(mon.plusDays(1), java.time.LocalTime.of(8, 0)), next?.at)
        assertEquals(1L, next?.item?.id)
        assertNull(Planner.nextReminder(listOf(item(3)), emptyList(), mon.atTime(10, 0)))
    }

    @Test
    fun `напоминания в промежутке, в том числе два на одну минуту`() {
        val items = listOf(item(1, remind = 9 * 60), item(2, remind = 9 * 60), item(3, remind = 11 * 60))
        val due = Planner.dueReminders(items, emptyList(), mon.atTime(8, 59), mon.atTime(9, 0))
        assertEquals(setOf(1L, 2L), due.map { it.item.id }.toSet())
    }
}

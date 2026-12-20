package com.takeyourbrain.app.data

import android.content.Context
import androidx.core.content.edit
import com.takeyourbrain.app.data.db.PlannerDao
import com.takeyourbrain.app.data.db.PlannerItem
import com.takeyourbrain.app.data.db.PlannerMark
import com.takeyourbrain.app.domain.Planner
import com.takeyourbrain.app.notifications.Notifications
import com.takeyourbrain.app.planner.PlannerAlarm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Ежедневник: рутинные дела по дням и отметки "выполнено". Напоминания — один будильник на ближайшее
 * ([PlannerAlarm]); когда он срабатывает, [onAlarm] показывает наступившие и ставит следующий.
 */
class PlannerRepository(
    private val context: Context,
    private val dao: PlannerDao,
) {
    private val mutex = Mutex()

    val items: Flow<List<PlannerItem>> = dao.observeItems()
    val marks: Flow<List<PlannerMark>> = dao.observeMarks()

    suspend fun get(id: Long): PlannerItem? = dao.get(id)

    /** Сохранить дело (новое — id 0). */
    suspend fun save(item: PlannerItem): Long = mutex.withLock {
        val id = if (item.id == 0L) dao.insert(item) else item.id.also { dao.update(item) }
        scheduleLocked()
        id
    }

    /** Отметить дело выполненным в день [day] или снять отметку. */
    suspend fun setDone(itemId: Long, day: LocalDate, done: Boolean) = mutex.withLock {
        if (done) {
            dao.putMark(PlannerMark(itemId, day.toEpochDay(), skipped = false, at = System.currentTimeMillis()))
        } else {
            dao.deleteMark(itemId, day.toEpochDay())
        }
        Notifications.cancelPlanner(context, itemId)
        scheduleLocked()
    }

    /** Убрать повторяющееся дело только из дня [day]. */
    suspend fun skipDay(itemId: Long, day: LocalDate) = mutex.withLock {
        dao.putMark(PlannerMark(itemId, day.toEpochDay(), skipped = true, at = System.currentTimeMillis()))
        Notifications.cancelPlanner(context, itemId)
        scheduleLocked()
    }

    /**
     * Удалить дело начиная с дня [from]: прошлые дни (и их галочки) остаются в истории.
     * Если раньше [from] дела не было — удаляется целиком.
     */
    suspend fun deleteFrom(item: PlannerItem, from: LocalDate) = mutex.withLock {
        val lastDay = from.toEpochDay() - 1
        if (item.repeatMask == 0 || lastDay < item.day) dao.delete(item.id) else dao.update(item.copy(endDay = lastDay))
        Notifications.cancelPlanner(context, item.id)
        scheduleLocked()
    }

    /** Будильник сработал: показать напоминания, время которых пришло, и поставить следующий. */
    suspend fun onAlarm() = mutex.withLock {
        val now = LocalDateTime.now()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Не показываем то, что давно прошло (телефон был выключен): не раньше часа назад
        val lastCheck = prefs.getLong(P_LAST_CHECK, 0L).takeIf { it > 0 }?.toLocalDateTime()
        val from = listOfNotNull(lastCheck, now.minusHours(1)).max()
        Planner.dueReminders(dao.items(), dao.marks(), from, now).forEach { Notifications.showPlanner(context, it.item) }
        prefs.edit { putLong(P_LAST_CHECK, now.toMillis()) }
        scheduleLocked()
    }

    /** Поставить будильник заново (после перезагрузки, смены времени). */
    suspend fun reschedule() = mutex.withLock { scheduleLocked() }

    private suspend fun scheduleLocked() {
        val now = LocalDateTime.now()
        // Отсюда считаем "что уже показали", чтобы старые напоминания не всплыли при следующем будильнике
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putLong(P_LAST_CHECK, now.toMillis()) }
        val next = Planner.nextReminder(dao.items(), dao.marks(), now)
        if (next == null) PlannerAlarm.cancel(context) else PlannerAlarm.schedule(context, next.at.toMillis())
    }

    private companion object {
        const val PREFS = "planner"
        const val P_LAST_CHECK = "last_check"
    }
}

private fun Long.toLocalDateTime(): LocalDateTime =
    LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(this), ZoneId.systemDefault())

private fun LocalDateTime.toMillis(): Long = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

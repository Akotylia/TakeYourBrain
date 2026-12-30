package com.takeyourbrain.app.data

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.takeyourbrain.app.domain.ScreenEvent
import com.takeyourbrain.app.domain.UsageCounter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** Считает, сколько времени приложения были на экране. Данные берёт из UsageStatsManager. */
class UsageRepository(context: Context) {

    private val usageStatsManager = context.getSystemService(UsageStatsManager::class.java)

    /** Время на экране за сегодня (с полуночи по местному времени) для каждого пакета, в миллисекундах. */
    suspend fun getTodayUsage(): Map<String, Long> = withContext(Dispatchers.IO) {
        computeUsage(from = startOfToday(), to = System.currentTimeMillis())
    }

    /**
     * Время на экране по дням за последние [days] дней (последний элемент — сегодня).
     * Каждый день считается отдельно, с полуночи до полуночи.
     */
    suspend fun getUsageByDay(days: Int): List<Pair<LocalDate, Map<String, Long>>> = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val now = System.currentTimeMillis()
        (days - 1 downTo 0).map { ago ->
            val date = today.minusDays(ago.toLong())
            val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), now)
            date to computeUsage(from, to)
        }
    }

    /** Время на экране за день [date] (с полуночи до полуночи) для каждого пакета. */
    suspend fun getUsageOn(date: LocalDate): Map<String, Long> = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis())
        computeUsage(from, to)
    }

    /** Время на экране для каждого пакета в промежутке [from, to). Сам подсчёт — в [UsageCounter]. */
    private fun computeUsage(from: Long, to: Long): Map<String, Long> {
        val counter = UsageCounter(from)
        val events = usageStatsManager.queryEvents(from, to)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val type = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> ScreenEvent.Type.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> ScreenEvent.Type.PAUSED
                UsageEvents.Event.ACTIVITY_STOPPED -> ScreenEvent.Type.STOPPED
                UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                UsageEvents.Event.DEVICE_SHUTDOWN -> ScreenEvent.Type.SCREEN_OFF
                else -> continue
            }
            counter.add(ScreenEvent(type, event.timeStamp, event.packageName.orEmpty(), event.className.orEmpty()))
        }
        return counter.finish(to)
    }

    private fun startOfToday(): Long =
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
}

package com.takeyourbrain.app.planner

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.alarms.Alarms
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Один будильник на ближайшее напоминание ежедневника. */
object PlannerAlarm {

    fun schedule(context: Context, at: Long) {
        Alarms.set(context, at, pendingIntent(context))
    }

    fun cancel(context: Context) {
        Alarms.cancel(context, pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, PlannerAlarmReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

/** Будильник сработал: показать напоминания ежедневника, время которых пришло. */
class PlannerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val planner = (context.applicationContext as TakeYourBrainApp).container.plannerRepository
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                planner.onAlarm()
            } finally {
                pending.finish()
            }
        }
    }
}

/** Кнопка "Готово" в уведомлении: отметить дело выполненным сегодня. */
class PlannerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ITEM_ID, 0L)
        if (id == 0L) return
        val planner = (context.applicationContext as TakeYourBrainApp).container.plannerRepository
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                planner.setDone(id, LocalDate.now(), true)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_ITEM_ID = "planner_item_id"
    }
}

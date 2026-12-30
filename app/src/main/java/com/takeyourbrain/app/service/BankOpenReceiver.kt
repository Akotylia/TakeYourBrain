package com.takeyourbrain.app.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.takeyourbrain.app.TakeYourBrainApp
import com.takeyourbrain.app.notifications.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Кнопка "Использовать время из банка" в предупреждении о лимите: включает банк приложения на сегодня. */
class BankOpenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.getStringExtra(EXTRA_PACKAGE) ?: return
        Notifications.cancelWarning(context, intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0))
        // Уведомление осталось со вчера — на новый день банк не включаем
        if (intent.getStringExtra(EXTRA_DAY) != LocalDate.now().toString()) return
        val bank = (context.applicationContext as TakeYourBrainApp).container.bankRepository
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                bank.openForToday(packageName)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val EXTRA_PACKAGE = "package"
        private const val EXTRA_DAY = "day"
        private const val EXTRA_NOTIFICATION_ID = "notification_id"

        /** Нажатие кнопки в уведомлении [notificationId] (свой номер у каждого приложения и дня). */
        fun intent(context: Context, packageName: String, notificationId: Int): PendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            Intent(context, BankOpenReceiver::class.java)
                .putExtra(EXTRA_PACKAGE, packageName)
                .putExtra(EXTRA_DAY, LocalDate.now().toString())
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}

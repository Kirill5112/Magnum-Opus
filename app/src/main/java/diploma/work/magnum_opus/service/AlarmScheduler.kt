package diploma.work.magnum_opus.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import diploma.work.magnum_opus.service.receiver.NotificationReceiver

/**
 * Планирование и отмена напоминаний о повторении материалов.
 */
class AlarmScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /**
     * Планирует напоминание на время [time]. На Android 12+ точный будильник
     * ставится только при выданном разрешении `SCHEDULE_EXACT_ALARM`, иначе
     * используется неточный будильник.
     */
    fun setAlarm(id: Long, time: Long) {
        val pendingIntent = buildPendingIntent(id)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()
            ) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
                return
            }
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    time,
                    pendingIntent,
                )
            } catch (_: SecurityException) {
                // Разрешение могли отозвать между проверкой и вызовом — ставим неточный.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
            }
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, time, pendingIntent)
        }
    }

    /** Отменяет запланированный будильник и снимает показанное уведомление. */
    fun cancelAlarm(id: Long) {
        alarmManager.cancel(buildPendingIntent(id))
        cancelNotification(id)
    }

    /** Снимает уведомление о повторении, не отменяя запланированный будильник. */
    fun cancelNotification(id: Long) {
        NotificationManagerCompat.from(appContext).cancel(requestCode(id))
    }

    private fun buildPendingIntent(id: Long): PendingIntent {
        val intent = Intent(appContext, NotificationReceiver::class.java).apply {
            putExtra("EXTRA_ID_LONG", id)
        }
        return PendingIntent.getBroadcast(
            appContext,
            requestCode(id),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun requestCode(id: Long): Int = (id % Int.MAX_VALUE).toInt()
}

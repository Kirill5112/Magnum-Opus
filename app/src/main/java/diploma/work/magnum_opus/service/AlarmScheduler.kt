package diploma.work.magnum_opus.service

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import diploma.work.magnum_opus.receiver.NotificationReceiver

/**
 * Планирование и отмена напоминаний о повторении материалов.
 */
class AlarmScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun setAlarm(id: Long, time: Long) {
        val intent = Intent(appContext, NotificationReceiver::class.java).apply {
            putExtra("EXTRA_ID_LONG", id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode(id),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, time, pendingIntent)
        }
    }

    @SuppressLint("MissingPermission")
    fun cancelAlarm(id: Long) {
        val intent = Intent(appContext, NotificationReceiver::class.java)
        val code = requestCode(id)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            code,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pendingIntent)
        NotificationManagerCompat.from(appContext).cancel(code)
    }

    private fun requestCode(id: Long): Int = (id % Int.MAX_VALUE).toInt()
}

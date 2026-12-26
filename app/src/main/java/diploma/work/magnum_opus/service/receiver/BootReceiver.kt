package diploma.work.magnum_opus.service.receiver

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.service.AlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Перепланирует активные напоминания после перезагрузки устройства, обновления
 * приложения и выдачи разрешения на точные будильники: в этих случаях
 * запланированные в системе будильники теряются.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        val action = intent?.action ?: return
        if (action !in HANDLED_ACTIONS) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val scheduler = AlarmScheduler(appContext)
                val now = System.currentTimeMillis()
                RepetitionRepository(appContext).getActiveReminders().forEach { reminder ->
                    // Просроченные напоминания показываем сразу, а не в прошлом.
                    val triggerTime = maxOf(reminder.timestamp, now)
                    scheduler.setAlarm(reminder.materialId, triggerTime)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}

package diploma.work.magnum_opus.receiver

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.RepetitionActivity
import diploma.work.magnum_opus.data.repository.MaterialRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotificationReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val id = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        if (id == -1L) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch {
            try {
                // Уведомление не показываем, если материал удалён или уже завершён.
                val material = MaterialRepository.getInstance(appContext).getMaterialById(id)
                if (material == null || material.isCompleted) return@launch

                val notificationManager = NotificationManagerCompat.from(appContext)
                // Разрешение могли отозвать в настройках — тогда просто не показываем уведомление.
                if (!hasNotificationPermission(appContext)) return@launch
                if (!notificationManager.areNotificationsEnabled()) return@launch

                val repetitionIntent = Intent(appContext, RepetitionActivity::class.java).apply {
                    putExtra("EXTRA_ID_LONG", id)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                val code = (id % Int.MAX_VALUE).toInt()
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    code,
                    repetitionIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val builder = NotificationCompat.Builder(appContext, "MagnumOpus")
                    .setSmallIcon(R.drawable.ic_launcher_background)
                    .setContentTitle(appContext.getString(R.string.notification_title))
                    .setContentText(
                        appContext.getString(R.string.notification_time_to_repeat, material.title)
                    )
                    .setAutoCancel(true)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(pendingIntent)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)

                notificationManager.notify(code, builder.build())
            } finally {
                pendingResult.finish()
            }
        }
    }

    /** На Android 13+ уведомления требуют разрешения POST_NOTIFICATIONS. */
    private fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
}

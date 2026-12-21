package diploma.work.magnum_opus.receiver

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.RepetitionActivity
import diploma.work.magnum_opus.data.repository.MaterialRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotificationReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val id = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        if (id == -1L) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch {
            try {
                val material = MaterialRepository.getInstance(appContext).getMaterialById(id)
                if (material == null) return@launch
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

                NotificationManagerCompat.from(appContext).notify(code, builder.build())
            } finally {
                pendingResult.finish()
            }
        }
    }
}

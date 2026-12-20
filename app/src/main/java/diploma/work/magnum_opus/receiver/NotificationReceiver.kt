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
import diploma.work.magnum_opus.db.DatabaseHelper

class NotificationReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val id = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        if (id == -1L) return
        val repetitionIntent = Intent(context, RepetitionActivity::class.java).apply {
            putExtra("EXTRA_ID_LONG", id)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val code = (id % Int.MAX_VALUE).toInt()
        val pendingIntent = PendingIntent.getActivity(
            context,
            code,
            repetitionIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val db = DatabaseHelper(context)
        val material = db.getMaterialById(id)
        db.close()
        if (material == null) return
        val builder = NotificationCompat.Builder(context, "MagnumOpus")
            .setSmallIcon(R.drawable.ic_launcher_background)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(
                context.getString(R.string.notification_time_to_repeat, material.title)
            )
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)

        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.notify(code, builder.build())
    }
}
package diploma.work.magnum_opus

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.app.NotificationManagerCompat
import diploma.work.magnum_opus.databinding.ActivityRepetitionBinding
import diploma.work.magnum_opus.db.DatabaseHelper
import diploma.work.magnum_opus.model.Repetition
import diploma.work.magnum_opus.receiver.NotificationReceiver
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation

class RepetitionActivity : BaseActivity<ActivityRepetitionBinding>() {

    companion object {
        fun setAlarm(context: Context, id: Long, time: Long) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, NotificationReceiver::class.java).apply {
                putExtra("EXTRA_ID_LONG", id)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                (id % Int.MAX_VALUE).toInt(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pendingIntent)
            } else
                alarmManager.set(AlarmManager.RTC_WAKEUP, time, pendingIntent)
        }

        @SuppressLint("MissingPermission")
        fun cancelAlarm(context: Context, id: Long) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, NotificationReceiver::class.java)
            val code = (id % Int.MAX_VALUE).toInt()
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            alarmManager.cancel(pendingIntent)
            val notificationManager = NotificationManagerCompat.from(context)
            notificationManager.cancel(code)
        }
    }

    private var isHide = true

    override fun createBinding(layoutInflater: LayoutInflater): ActivityRepetitionBinding =
        ActivityRepetitionBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        val db = DatabaseHelper(this)
        val material = db.getMaterialById(id)
        val notificationManager = NotificationManagerCompat.from(this@RepetitionActivity)
        if (material == null) {
            Toast.makeText(this, R.string.material_not_found, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        if (material.isCompleted) {
            Toast.makeText(this, R.string.repetition_already_completed, Toast.LENGTH_SHORT)
                .show()
            finish()
            return
        }
        notificationManager.cancel((id % Int.MAX_VALUE).toInt())
        with(binding) {
            repTitle.text = material.title
            repMultiLineTextView.text = material.content
            val text = getString(R.string.repetition_hint, material.title)
            repHt.text = text
            repShowHide.setOnClickListener {
                it.pressAnimation()
                isHide = isHide.not()
                val src = if (isHide) R.drawable.ic_eye_crossed else R.drawable.ic_eye
                repShowHide.setImageDrawable(
                    AppCompatResources.getDrawable(
                        this@RepetitionActivity,
                        src
                    )
                )
                if (isHide) {
                    repContent.visibility = View.INVISIBLE
                    rephintT.visibility = View.VISIBLE
                } else {
                    repContent.visibility = View.VISIBLE
                    rephintT.visibility = View.INVISIBLE
                }
            }
            repSb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean
                ) {
                    repSbTv.text = "$progress"
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {

                }

                override fun onStopTrackingTouch(seekBar: SeekBar?) {

                }
            })
            repBtnEnd.setOnClickListener {
                it.pressAnimation()
                notificationManager.cancel((id % Int.MAX_VALUE).toInt())
                val repetition = db.getLastRepetition(id)
                if (repetition == null) {
                    Toast.makeText(
                        this@RepetitionActivity,
                        R.string.repetition_not_found,
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }
                repetition.timestamp = System.currentTimeMillis()
                repetition.valuation = repSb.progress
                db.updateRepetition(repetition)
                val quantity = db.getQuantity(material.intervalsId)
                if (repetition.number >= quantity) {
                    Toast.makeText(
                        this@RepetitionActivity,
                        R.string.last_repetition_completed,
                        Toast.LENGTH_SHORT
                    ).show()
                    material.isCompleted = true
                    db.updateMaterial(material)
                } else {
                    val delay = db.getIntervalDelay(material.intervalsId, repetition.number + 1)
                    if (delay == null) {
                        Toast.makeText(
                            this@RepetitionActivity,
                            R.string.next_delay_missing,
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    val delayInMillis = delay * 60 * 1000
                    val triggerTime = System.currentTimeMillis() + delayInMillis
                    val newRepetition = Repetition(
                        materialId = repetition.materialId,
                        number = repetition.number + 1,
                        timestamp = triggerTime,
                        valuation = -1
                    )
                    if (db.saveRepetition(newRepetition) == null) {
                        Toast.makeText(
                            this@RepetitionActivity,
                            R.string.next_repetition_schedule_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    } else
                        setAlarm(this@RepetitionActivity, newRepetition.materialId, triggerTime)
                }
                db.close()
                finish()
            }
            repBtnLeft.setOnClickListener {
                it.pressAnimation()
                notificationManager.cancel((id % Int.MAX_VALUE).toInt())
                finish()
            }
        }
    }
}
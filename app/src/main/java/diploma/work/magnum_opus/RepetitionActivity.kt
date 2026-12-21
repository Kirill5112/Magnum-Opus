package diploma.work.magnum_opus

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.databinding.ActivityRepetitionBinding
import diploma.work.magnum_opus.model.Repetition
import diploma.work.magnum_opus.model.StudyMaterial
import diploma.work.magnum_opus.service.AlarmScheduler
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import kotlinx.coroutines.launch

class RepetitionActivity : BaseActivity<ActivityRepetitionBinding>() {

    private val materialRepository by lazy { MaterialRepository.getInstance(this@RepetitionActivity) }
    private val intervalsRepository by lazy { IntervalsRepository(this@RepetitionActivity) }
    private val repetitionRepository by lazy { RepetitionRepository(this@RepetitionActivity) }
    private val alarmScheduler by lazy { AlarmScheduler(this@RepetitionActivity) }

    private var isHide = true
    private var isCompleting = false

    override fun createBinding(layoutInflater: LayoutInflater): ActivityRepetitionBinding =
        ActivityRepetitionBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        val notificationManager = NotificationManagerCompat.from(this@RepetitionActivity)
        val code = (id % Int.MAX_VALUE).toInt()
        if (id == -1L) {
            Toast.makeText(this, R.string.error_no_id, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        notificationManager.cancel(code)

        lifecycleScope.launch {
            val material = materialRepository.getMaterialById(id)
            if (material == null) {
                Toast.makeText(this@RepetitionActivity, R.string.material_not_found, Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            if (material.isCompleted) {
                Toast.makeText(this@RepetitionActivity, R.string.repetition_already_completed, Toast.LENGTH_SHORT)
                    .show()
                finish()
                return@launch
            }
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
                    notificationManager.cancel(code)
                    completeRepetition(material, id, repSb.progress)
                }
                repBtnLeft.setOnClickListener {
                    it.pressAnimation()
                    notificationManager.cancel(code)
                    finish()
                }
            }
        }
    }

    /**
     * Записывает оценку повторения и создаёт следующее повторение,
     * либо помечает материал завершённым.
     */
    private fun completeRepetition(material: StudyMaterial, id: Long, valuation: Int) {
        if (isCompleting) return
        isCompleting = true
        lifecycleScope.launch {
            val repetition = repetitionRepository.getLastRepetition(id)
            if (repetition == null) {
                Toast.makeText(
                    this@RepetitionActivity,
                    R.string.repetition_not_found,
                    Toast.LENGTH_SHORT
                ).show()
                isCompleting = false
                return@launch
            }
            repetition.timestamp = System.currentTimeMillis()
            repetition.valuation = valuation
            repetitionRepository.updateRepetition(repetition)
            val quantity = intervalsRepository.getQuantity(material.intervalsId)
            if (repetition.number >= quantity) {
                Toast.makeText(
                    this@RepetitionActivity,
                    R.string.last_repetition_completed,
                    Toast.LENGTH_SHORT
                ).show()
                material.isCompleted = true
                materialRepository.updateMaterial(material)
                finish()
            } else {
                val delay = intervalsRepository.getIntervalDelay(material.intervalsId, repetition.number + 1)
                if (delay == null) {
                    Toast.makeText(
                        this@RepetitionActivity,
                        R.string.next_delay_missing,
                        Toast.LENGTH_SHORT
                    ).show()
                    isCompleting = false
                    return@launch
                }
                val delayInMillis = delay * 60 * 1000
                val triggerTime = System.currentTimeMillis() + delayInMillis
                val newRepetition = Repetition(
                    materialId = repetition.materialId,
                    number = repetition.number + 1,
                    timestamp = triggerTime,
                    valuation = -1
                )
                if (repetitionRepository.saveRepetition(newRepetition) == null) {
                    Toast.makeText(
                        this@RepetitionActivity,
                        R.string.next_repetition_schedule_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    alarmScheduler.setAlarm(newRepetition.materialId, triggerTime)
                }
                finish()
            }
            isCompleting = false
        }
    }
}

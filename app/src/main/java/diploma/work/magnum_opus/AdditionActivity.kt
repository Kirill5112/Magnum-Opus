package diploma.work.magnum_opus

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.lifecycle.lifecycleScope
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.databinding.ActivityAdditionBinding
import diploma.work.magnum_opus.model.Intervals
import diploma.work.magnum_opus.model.Repetition
import diploma.work.magnum_opus.model.StudyMaterial
import diploma.work.magnum_opus.service.AlarmScheduler
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import kotlinx.coroutines.launch

class AdditionActivity : BaseActivity<ActivityAdditionBinding>() {

    /** На экране есть поле ввода — учитываем высоту клавиатуры. */
    override val imeAware: Boolean = true

    private val materialRepository by lazy { MaterialRepository.getInstance(this@AdditionActivity) }
    private val intervalsRepository by lazy { IntervalsRepository(this@AdditionActivity) }
    private val repetitionRepository by lazy { RepetitionRepository(this@AdditionActivity) }
    private val alarmScheduler by lazy { AlarmScheduler(this@AdditionActivity) }
    private var isSaving = false

    override fun createBinding(layoutInflater: LayoutInflater): ActivityAdditionBinding =
        ActivityAdditionBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val idEdit = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        binding.addBtnLeft.setOnClickListener {
            finish()
        }

        lifecycleScope.launch {
            val materialEdit: StudyMaterial? = if (idEdit != -1L)
                materialRepository.getMaterialById(idEdit)
            else
                null
            val listIntervals = intervalsRepository.getIntervalsList()
            var intervalsId = 1L
            with(binding) {
                val spinAdapter = ArrayAdapter(
                    this@AdditionActivity,
                    android.R.layout.simple_spinner_item,
                    listIntervals
                ).also {
                    it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                }
                addSpin.apply {
                    adapter = spinAdapter
                    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                        override fun onItemSelected(
                            parent: AdapterView<*>,
                            view: View?,
                            position: Int,
                            id: Long
                        ) {
                            val selectedItem = parent.getItemAtPosition(position) as Intervals
                            intervalsId = selectedItem.id
                        }

                        override fun onNothingSelected(parent: AdapterView<*>) {

                        }
                    }
                }
                if (materialEdit != null) {
                    additionTitle.setText(materialEdit.title)
                    addTitle.setText(R.string.edit_material_title)
                    multiLineEditText.setText(materialEdit.content)
                    addSpin.setSelection(
                        listIntervals.indexOfFirst { i -> i.id == materialEdit.intervalsId }
                    )
                    btnAdd.setImageDrawable(
                        AppCompatResources.getDrawable(
                            this@AdditionActivity,
                            R.drawable.ic_confirmation
                        )
                    )
                } else
                    btnAdd.setImageDrawable(
                        AppCompatResources.getDrawable(
                            this@AdditionActivity,
                            R.drawable.ic_add
                        )
                    )

                btnAdd.setOnClickListener {
                    if (isSaving) return@setOnClickListener
                    isSaving = true
                    it.pressAnimation()
                    val material = StudyMaterial(
                        id = materialEdit?.id,
                        intervalsId = intervalsId,
                        title = additionTitle.text.toString(),
                        content = multiLineEditText.text.toString(),
                        createdAt = System.currentTimeMillis(),
                        isCompleted = materialEdit?.isCompleted ?: false
                    )
                    if (materialEdit == null) {
                        saveNewMaterial(material)
                    } else {
                        updateExistingMaterial(material)
                    }
                }
            }
        }
    }

    private fun saveNewMaterial(material: StudyMaterial) {
        lifecycleScope.launch {
            try {
                val id = materialRepository.saveMaterial(material)
                if (id == null) {
                    Toast.makeText(
                        this@AdditionActivity,
                        R.string.material_save_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }
                val delay = intervalsRepository.getIntervalDelay(material.intervalsId, 1)
                if (delay == null) {
                    Toast.makeText(
                        this@AdditionActivity,
                        R.string.first_delay_missing,
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }
                val delayInMillis = delay * 60 * 1000
                val triggerTime = System.currentTimeMillis() + delayInMillis
                val repetition = Repetition(
                    materialId = id,
                    number = 1,
                    timestamp = triggerTime,
                    valuation = -1
                )
                if (repetitionRepository.saveRepetition(repetition) == null) {
                    Toast.makeText(
                        this@AdditionActivity,
                        R.string.first_repetition_create_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    alarmScheduler.setAlarm(id, triggerTime)
                }
                finish()
            } finally {
                isSaving = false
            }
        }
    }

    private fun updateExistingMaterial(material: StudyMaterial) {
        lifecycleScope.launch {
            try {
                materialRepository.updateMaterial(material)
                finish()
            } finally {
                isSaving = false
            }
        }
    }
}

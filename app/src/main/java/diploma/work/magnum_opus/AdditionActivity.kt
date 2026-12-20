package diploma.work.magnum_opus

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import diploma.work.magnum_opus.RepetitionActivity.Companion.setAlarm
import diploma.work.magnum_opus.databinding.ActivityAdditionBinding
import diploma.work.magnum_opus.db.DatabaseHelper
import diploma.work.magnum_opus.model.Intervals
import diploma.work.magnum_opus.model.Repetition
import diploma.work.magnum_opus.model.StudyMaterial
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation

class AdditionActivity : BaseActivity<ActivityAdditionBinding>() {

    /** На экране есть поле ввода — учитываем высоту клавиатуры. */
    override val imeAware: Boolean = true

    override fun createBinding(layoutInflater: LayoutInflater): ActivityAdditionBinding =
        ActivityAdditionBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = DatabaseHelper(this@AdditionActivity)
        var intervalsId = 1L
        val idEdit = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        val materialEdit: StudyMaterial? = if (idEdit != -1L)
            db.getMaterialById(idEdit)
        else
            null
        with(binding) {
            addBtnLeft.setOnClickListener {
                finish()
            }
            btnAdd.setOnClickListener {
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
                    val id = db.saveMaterial(material)
                    if (id == null) {
                        Toast.makeText(
                            this@AdditionActivity,
                            R.string.material_save_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    val delay = db.getIntervalDelay(material.intervalsId, 1)
                    if (delay == null) {
                        Toast.makeText(
                            this@AdditionActivity,
                            R.string.first_delay_missing,
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    val delayInMillis = delay * 60 * 1000
                    val triggerTime = System.currentTimeMillis() + delayInMillis
                    setAlarm(this@AdditionActivity, id, triggerTime)
                    val repetition = Repetition(
                        materialId = id,
                        number = 1,
                        timestamp = triggerTime,
                        valuation = -1
                    )
                    if (db.saveRepetition(repetition) == null) {
                        Toast.makeText(
                            this@AdditionActivity,
                            R.string.first_repetition_create_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    db.updateMaterial(material)
                }
                db.close()
                finish()
            }
            val listIntervals = db.getIntervalsList()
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
                addSpin.setSelection(listIntervals.indexOfFirst { i -> i.id == materialEdit.intervalsId })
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
        }
    }
}
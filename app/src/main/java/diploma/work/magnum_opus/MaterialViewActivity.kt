package diploma.work.magnum_opus

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import diploma.work.magnum_opus.adapter.RepetitionAdapter
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.databinding.ActivityMaterialViewBinding
import diploma.work.magnum_opus.model.StudyMaterial
import diploma.work.magnum_opus.service.AlarmScheduler
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import kotlinx.coroutines.launch

class MaterialViewActivity : BaseActivity<ActivityMaterialViewBinding>() {

    companion object {
        private const val ID_REMOVE = 1
        private const val ID_EDIT = 2
        private const val ID_SCROLL = 3
    }

    private val materialRepository by lazy { MaterialRepository.getInstance(this@MaterialViewActivity) }
    private val repetitionRepository by lazy { RepetitionRepository(this@MaterialViewActivity) }
    private val alarmScheduler by lazy { AlarmScheduler(this@MaterialViewActivity) }

    private var materialId: Long = -1L

    override fun createBinding(layoutInflater: LayoutInflater): ActivityMaterialViewBinding =
        ActivityMaterialViewBinding.inflate(layoutInflater)

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra("EXTRA_ID_LONG", -1L)
        if (id == -1L) {
            binding.matViewTitle.text = getString(R.string.error_no_id)
            return
        }
        materialId = id

        val windowInsets = ViewCompat.getRootWindowInsets(binding.main)
        with(binding) {
            mvBtnLeft.setOnClickListener {
                it.pressAnimation()
                finish()
            }
        }

        observeMaterial(id, windowInsets)
    }

    /**
     * Подписывается на Flow материала: при изменении материала (например, после редактирования)
     * экран автоматически обновляется.
     */
    private fun observeMaterial(id: Long, windowInsets: WindowInsetsCompat?) {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                materialRepository.observeMaterial(id).collect { material ->
                    if (material == null) {
                        binding.matViewTitle.text = getString(R.string.material_not_found)
                        Toast.makeText(this@MaterialViewActivity, R.string.material_not_found, Toast.LENGTH_SHORT).show()
                        finish()
                        return@collect
                    }
                    updateUi(material, windowInsets)
                }
            }
        }
    }

    private suspend fun updateUi(material: StudyMaterial, windowInsets: WindowInsetsCompat?) {
        val repetitions = repetitionRepository.getRepetitionsList(materialId)
        with(binding) {
            if (material.title.isNotBlank())
                matViewTitle.text = material.title
            mvList.apply {
                layoutManager = LinearLayoutManager(this@MaterialViewActivity)
                adapter = RepetitionAdapter(repetitions, material.content)
                applyWindowInsetsToRecyclerView(mvList, windowInsets)
            }
            more.setOnClickListener {
                it.pressAnimation()
                showPopupMenu(more, material, mvList, materialId)
            }
        }
    }

    private fun showPopupMenu(
        view: View,
        material: StudyMaterial,
        mvList: RecyclerView,
        id: Long
    ) {
        val popupMenu = PopupMenu(view.context, view)

        popupMenu.menu.add(0, ID_REMOVE, Menu.NONE, getString(R.string.delete))
        popupMenu.menu.add(0, ID_EDIT, Menu.NONE, getString(R.string.edit))
        if ((mvList.adapter?.itemCount ?: 0) >= 4)
            popupMenu.menu.add(0, ID_SCROLL, Menu.NONE, getString(R.string.to_table))
        popupMenu.setOnMenuItemClickListener {
            when (it.itemId) {
                ID_REMOVE -> {
                    lifecycleScope.launch {
                        materialRepository.deleteMaterial(id)
                        alarmScheduler.cancelAlarm(id)
                        finish()
                    }
                }

                ID_EDIT -> {
                    if (!material.isCompleted)
                        editMaterial(id)
                    else
                        Toast.makeText(
                            this,
                            R.string.material_repetition_completed,
                            Toast.LENGTH_SHORT
                        ).show()
                }

                ID_SCROLL -> {
                    val count = mvList.adapter?.itemCount ?: 0
                    if (count >= 4)
                        mvList.smoothScrollToPosition(count - 2)
                }
            }
            return@setOnMenuItemClickListener true
        }
        popupMenu.show()
    }

    private fun editMaterial(id: Long) {
        val intent = Intent(this@MaterialViewActivity, AdditionActivity::class.java)
        intent.putExtra("EXTRA_ID_LONG", id)
        startActivity(intent)
    }

    private fun applyWindowInsetsToRecyclerView(
        recyclerView: RecyclerView,
        windowInsets: WindowInsetsCompat?
    ) {
        windowInsets?.let {
            val systemBars = it.getInsets(WindowInsetsCompat.Type.systemBars())
            recyclerView.updatePadding(bottom = systemBars.bottom)
        }
    }
}

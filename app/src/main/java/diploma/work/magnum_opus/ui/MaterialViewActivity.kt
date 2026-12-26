package diploma.work.magnum_opus.ui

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
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.databinding.ActivityMaterialViewBinding
import diploma.work.magnum_opus.service.AlarmScheduler
import diploma.work.magnum_opus.ui.adapter.RepetitionAdapter
import diploma.work.magnum_opus.ui.common.AppSavedStateViewModelFactory
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import diploma.work.magnum_opus.ui.item.RepetitionRow
import diploma.work.magnum_opus.ui.item.toRepetitionRows
import diploma.work.magnum_opus.ui.viewmodel.MaterialViewData
import diploma.work.magnum_opus.ui.viewmodel.MaterialViewViewModel
import diploma.work.magnum_opus.ui.viewmodel.UiEvent
import diploma.work.magnum_opus.ui.viewmodel.UiState
import kotlinx.coroutines.launch

class MaterialViewActivity : BaseActivity<ActivityMaterialViewBinding>() {

    companion object {
        private const val ID_REMOVE = 1
        private const val ID_EDIT = 2
        private const val ID_SCROLL = 3
    }

    private val viewModel: MaterialViewViewModel by lazy {
        val id = intent.getLongExtra(MaterialViewViewModel.KEY_MATERIAL_ID, MaterialViewViewModel.INVALID_ID)
        ViewModelProvider(
            this,
            AppSavedStateViewModelFactory { handle ->
                handle[MaterialViewViewModel.KEY_MATERIAL_ID] = id
                MaterialViewViewModel(
                    materialRepository = MaterialRepository.getInstance(application),
                    repetitionRepository = RepetitionRepository(application),
                    alarmScheduler = AlarmScheduler(application),
                    savedStateHandle = handle,
                )
            },
        )[MaterialViewViewModel::class.java]
    }

    private var errorShown = false
    private lateinit var repetitionAdapter: RepetitionAdapter

    override fun createBinding(layoutInflater: LayoutInflater): ActivityMaterialViewBinding =
        ActivityMaterialViewBinding.inflate(layoutInflater)

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val windowInsets = ViewCompat.getRootWindowInsets(binding.main)
        with(binding) {
            mvBtnLeft.setOnClickListener {
                it.pressAnimation()
                finish()
            }
            more.setOnClickListener {
                it.pressAnimation()
                showPopupMenu(it)
            }
            mvList.layoutManager = LinearLayoutManager(this@MaterialViewActivity)
            repetitionAdapter = RepetitionAdapter()
            mvList.adapter = repetitionAdapter
        }

        observeState(windowInsets)
        observeEvents()
    }

    /**
     * Подписывается на состояние экрана: при изменении материала (например, после
     * редактирования) экран автоматически обновляется.
     */
    private fun observeState(windowInsets: WindowInsetsCompat?) {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        is UiState.Loading -> Unit
                        is UiState.Error -> renderError(state.messageRes)
                        is UiState.Content -> renderContent(state.data, windowInsets)
                    }
                }
            }
        }
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is UiEvent.Finish -> finish()
                        is UiEvent.OpenEdit -> editMaterial(event.materialId)
                        is UiEvent.Failure -> Toast.makeText(
                            this@MaterialViewActivity,
                            event.messageRes,
                            Toast.LENGTH_SHORT,
                        ).show()

                        else -> Unit
                    }
                }
            }
        }
    }

    private fun renderContent(data: MaterialViewData, windowInsets: WindowInsetsCompat?) {
        with(binding) {
            if (data.material.title.isNotBlank()) {
                matViewTitle.text = data.material.title
            }
            mvList.apply {
                repetitionAdapter.submitList(
                    data.repetitions.toRepetitionRows(data.material.content),
                )
                applyWindowInsetsToRecyclerView(this, windowInsets)
            }
        }
    }

    private fun renderError(messageRes: Int) {
        if (errorShown) return
        errorShown = true
        binding.matViewTitle.text = getString(messageRes)
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun showPopupMenu(view: View) {
        val popupMenu = PopupMenu(view.context, view)
        // Пункт «К таблице» нужен только если таблица повторений непустая.
        val tablePosition = repetitionAdapter.currentList.indexOfFirst {
            it is RepetitionRow.Item
        }

        popupMenu.menu.add(0, ID_REMOVE, Menu.NONE, getString(R.string.delete))
        popupMenu.menu.add(0, ID_EDIT, Menu.NONE, getString(R.string.edit))
        if (tablePosition >= 0) {
            popupMenu.menu.add(0, ID_SCROLL, Menu.NONE, getString(R.string.to_table))
        }
        popupMenu.setOnMenuItemClickListener {
            when (it.itemId) {
                ID_REMOVE -> viewModel.delete()

                ID_EDIT -> viewModel.onEditRequested()

                ID_SCROLL ->
                    if (tablePosition >= 0) {
                        binding.mvList.smoothScrollToPosition(tablePosition)
                    }
            }
            return@setOnMenuItemClickListener true
        }
        popupMenu.show()
    }

    private fun editMaterial(id: Long) {
        val intent = Intent(this, AdditionActivity::class.java)
        intent.putExtra(MaterialViewViewModel.KEY_MATERIAL_ID, id)
        startActivity(intent)
    }

    private fun applyWindowInsetsToRecyclerView(recyclerView: RecyclerView, windowInsets: WindowInsetsCompat?) {
        windowInsets?.let {
            val systemBars = it.getInsets(WindowInsetsCompat.Type.systemBars())
            recyclerView.updatePadding(bottom = systemBars.bottom)
        }
    }
}

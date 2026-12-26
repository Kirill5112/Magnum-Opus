package diploma.work.magnum_opus.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.databinding.ActivityIntervalsBinding
import diploma.work.magnum_opus.domain.model.Intervals
import diploma.work.magnum_opus.ui.adapter.IntervalsAdapter
import diploma.work.magnum_opus.ui.common.AppViewModelFactory
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import diploma.work.magnum_opus.ui.dialog.CreateIntervalsDialog
import diploma.work.magnum_opus.ui.viewmodel.IntervalsUiState
import diploma.work.magnum_opus.ui.viewmodel.IntervalsViewModel
import diploma.work.magnum_opus.ui.viewmodel.UiEvent
import kotlinx.coroutines.launch
import java.util.Locale

class IntervalsActivity :
    BaseActivity<ActivityIntervalsBinding>(),
    CreateIntervalsDialog.OnIntervalsCreatedListener {

    private val viewModel: IntervalsViewModel by lazy {
        ViewModelProvider(
            this,
            AppViewModelFactory { application ->
                IntervalsViewModel(IntervalsRepository(application))
            },
        )[IntervalsViewModel::class.java]
    }
    private lateinit var intervalsAdapter: IntervalsAdapter

    override fun createBinding(layoutInflater: LayoutInflater): ActivityIntervalsBinding = ActivityIntervalsBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intervalsAdapter = IntervalsAdapter(
            onOpen = ::openIntervals,
            onItemClick = { item -> onIntervalsClick(item) },
            onItemLongClick = { item -> viewModel.toggleSelection(item.id) },
        )
        with(binding) {
            intervalsList.apply {
                layoutManager = LinearLayoutManager(this@IntervalsActivity)
                adapter = intervalsAdapter
            }
            interBtnLeft.setOnClickListener {
                it.pressAnimation()
                finish()
            }
            interBtnNew.setOnClickListener {
                it.pressAnimation()
                val dialog = CreateIntervalsDialog()
                dialog.show(supportFragmentManager, "createIntervalsDialog")
            }
            intervalsBtnDel.setOnClickListener { viewModel.deleteSelected() }
            interBtnCancel.setOnClickListener { viewModel.clearSelection() }
        }
        observeState()
        observeEvents()
    }

    /** Одиночное нажатие: в режиме выбора — выделяем набор, иначе открываем его. */
    private fun onIntervalsClick(item: Intervals) {
        if (viewModel.state.value.isSelectionMode) {
            viewModel.toggleSelection(item.id)
        } else {
            openIntervals(item)
        }
    }

    private fun openIntervals(item: Intervals) {
        val intent = Intent(this, IntervalsViewActivity::class.java)
        intent.putExtra(IntervalsViewModel.KEY_INTERVALS_ID, item.id)
        startActivity(intent)
    }

    /**
     * Подписывается на состояние экрана: список наборов и режим выбора
     * обновляются после создания или удаления набора.
     */
    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state -> render(state) }
            }
        }
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is UiEvent.OpenIntervalsView -> {
                            val intent = Intent(this@IntervalsActivity, IntervalsViewActivity::class.java)
                            intent.putExtra(IntervalsViewModel.KEY_INTERVALS_ID, event.intervalsId)
                            startActivity(intent)
                        }

                        is UiEvent.Failure -> Toast.makeText(
                            this@IntervalsActivity,
                            event.messageRes,
                            Toast.LENGTH_SHORT,
                        ).show()

                        else -> Unit
                    }
                }
            }
        }
    }

    private fun render(state: IntervalsUiState) {
        intervalsAdapter.submit(state.items, state.selectedIds)
        with(binding) {
            if (state.isSelectionMode) {
                intervalsContainer.visibility = View.INVISIBLE
                interContainerAlt.visibility = View.VISIBLE
                intervalsCounter.text = String.format(Locale.getDefault(), "%d", state.selectedCount)
            } else {
                intervalsContainer.visibility = View.VISIBLE
                interContainerAlt.visibility = View.GONE
            }
        }
    }

    override fun onIntervalsCreated(title: String) {
        viewModel.createIntervals(title)
    }
}

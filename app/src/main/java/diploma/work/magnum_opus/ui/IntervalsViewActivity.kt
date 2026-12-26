package diploma.work.magnum_opus.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.databinding.ActivityIntervalsViewBinding
import diploma.work.magnum_opus.ui.adapter.InterAdapter
import diploma.work.magnum_opus.ui.common.AppSavedStateViewModelFactory
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.PluralText
import diploma.work.magnum_opus.ui.common.pressAnimation
import diploma.work.magnum_opus.ui.viewmodel.IntervalsViewData
import diploma.work.magnum_opus.ui.viewmodel.IntervalsViewModel
import diploma.work.magnum_opus.ui.viewmodel.IntervalsViewViewModel
import diploma.work.magnum_opus.ui.viewmodel.UiState
import kotlinx.coroutines.launch

class IntervalsViewActivity : BaseActivity<ActivityIntervalsViewBinding>() {

    private val viewModel: IntervalsViewViewModel by lazy {
        val intervalsId =
            intent.getLongExtra(IntervalsViewModel.KEY_INTERVALS_ID, IntervalsViewViewModel.INVALID_ID)
        ViewModelProvider(
            this,
            AppSavedStateViewModelFactory { handle ->
                handle[IntervalsViewModel.KEY_INTERVALS_ID] = intervalsId
                IntervalsViewViewModel(
                    intervalsRepository = IntervalsRepository(application),
                    savedStateHandle = handle,
                )
            },
        )[IntervalsViewViewModel::class.java]
    }

    private lateinit var interAdapter: InterAdapter
    private var errorShown = false

    /** На экране есть редактируемые поля — учитываем высоту клавиатуры. */
    override val imeAware: Boolean = true

    override fun createBinding(layoutInflater: LayoutInflater): ActivityIntervalsViewBinding =
        ActivityIntervalsViewBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        interAdapter = InterAdapter(
            onDelete = { number -> viewModel.deleteInter(number) },
            onSave = { number, delay -> viewModel.saveInter(number, delay) },
        )
        with(binding) {
            interList.apply {
                layoutManager = LinearLayoutManager(this@IntervalsViewActivity)
                adapter = interAdapter
            }
            intervalsViewBtnLeft.setOnClickListener {
                it.pressAnimation()
                finish()
            }
            interViewBtnNew.setOnClickListener {
                it.pressAnimation()
                viewModel.addDelay()
            }
            interViewNew.setOnClickListener { viewModel.addDelay() }
            intervalsViewInfo.setOnClickListener { it.pressAnimation() }
        }

        observeState()
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        is UiState.Loading -> Unit
                        is UiState.Error -> renderError(state.messageRes)
                        is UiState.Content -> renderContent(state.data)
                    }
                }
            }
        }
    }

    private fun renderError(messageRes: Int) {
        if (errorShown) return
        errorShown = true
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun renderContent(data: IntervalsViewData) {
        with(binding) {
            intervalsViewTitle.text = data.intervals.title
            interViewCount.text = PluralText.intervalsText(data.delays.size)
            interAdapter.submit(data.delays)
        }
    }
}

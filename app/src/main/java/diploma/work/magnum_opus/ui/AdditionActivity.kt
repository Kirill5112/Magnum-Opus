package diploma.work.magnum_opus.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.databinding.ActivityAdditionBinding
import diploma.work.magnum_opus.domain.model.Intervals
import diploma.work.magnum_opus.service.AlarmScheduler
import diploma.work.magnum_opus.ui.common.AppSavedStateViewModelFactory
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import diploma.work.magnum_opus.ui.viewmodel.AdditionUiState
import diploma.work.magnum_opus.ui.viewmodel.AdditionViewModel
import diploma.work.magnum_opus.ui.viewmodel.UiEvent
import kotlinx.coroutines.launch

class AdditionActivity : BaseActivity<ActivityAdditionBinding>() {

    /** На экране есть поле ввода — учитываем высоту клавиатуры. */
    override val imeAware: Boolean = true

    private val viewModel: AdditionViewModel by lazy {
        val idEdit = intent.getLongExtra(AdditionViewModel.KEY_MATERIAL_ID, AdditionViewModel.INVALID_ID)
        ViewModelProvider(
            this,
            AppSavedStateViewModelFactory { handle ->
                handle[AdditionViewModel.KEY_MATERIAL_ID] = idEdit
                AdditionViewModel(
                    materialRepository = MaterialRepository.getInstance(application),
                    intervalsRepository = IntervalsRepository(application),
                    repetitionRepository = RepetitionRepository(application),
                    alarmScheduler = AlarmScheduler(application),
                    savedStateHandle = handle,
                )
            },
        )[AdditionViewModel::class.java]
    }

    private var intervalsAdapter: ArrayAdapter<Intervals>? = null

    override fun createBinding(layoutInflater: LayoutInflater): ActivityAdditionBinding = ActivityAdditionBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding.addBtnLeft.setOnClickListener { finish() }

        binding.additionTitle.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                viewModel.onTitleChange(s?.toString().orEmpty())
            }
        })
        binding.multiLineEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                viewModel.onContentChange(s?.toString().orEmpty())
            }
        })
        binding.addSpin.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                val selected = parent.getItemAtPosition(position) as? Intervals ?: return
                viewModel.onIntervalsSelected(selected.id)
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }
        binding.btnAdd.setOnClickListener {
            it.pressAnimation()
            viewModel.save()
        }

        observeState()
        observeEvents()
    }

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
                        is UiEvent.Finish -> finish()
                        is UiEvent.Failure -> Toast.makeText(
                            this@AdditionActivity,
                            event.messageRes,
                            Toast.LENGTH_SHORT,
                        ).show()

                        else -> Unit
                    }
                }
            }
        }
    }

    private fun render(state: AdditionUiState) {
        with(binding) {
            // Поля ввода не перетираем, если пользователь уже печатает.
            if (additionTitle.text.toString() != state.title) {
                additionTitle.setText(state.title)
            }
            if (multiLineEditText.text.toString() != state.content) {
                multiLineEditText.setText(state.content)
            }
            if (state.isEditMode) {
                addTitle.setText(R.string.edit_material_title)
                btnAdd.setImageDrawable(
                    AppCompatResources.getDrawable(this@AdditionActivity, R.drawable.ic_confirmation),
                )
            } else {
                addTitle.setText(R.string.addition_title)
                btnAdd.setImageDrawable(
                    AppCompatResources.getDrawable(this@AdditionActivity, R.drawable.ic_add),
                )
            }
            btnAdd.isEnabled = !state.isSaving
            renderIntervals(state)
        }
    }

    private fun renderIntervals(state: AdditionUiState) {
        val adapter = intervalsAdapter ?: ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            // Копия нужна, потому что ArrayAdapter хранит переданный список и мутирует его:
            // state.intervals может быть неизменяемым (emptyList / список Room).
            ArrayList(state.intervals),
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            binding.addSpin.adapter = it
            intervalsAdapter = it
        }
        if (adapter.count != state.intervals.size) {
            adapter.clear()
            adapter.addAll(state.intervals)
            adapter.notifyDataSetChanged()
        }
        val selectedIndex = state.intervals.indexOfFirst { it.id == state.selectedIntervalsId }
        if (selectedIndex >= 0 && binding.addSpin.selectedItemPosition != selectedIndex) {
            binding.addSpin.setSelection(selectedIndex)
        }
    }
}

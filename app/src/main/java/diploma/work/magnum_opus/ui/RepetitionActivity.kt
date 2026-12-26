package diploma.work.magnum_opus.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.ai.AiEvaluationRepository
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.databinding.ActivityRepetitionBinding
import diploma.work.magnum_opus.service.AlarmScheduler
import diploma.work.magnum_opus.ui.common.AppSavedStateViewModelFactory
import diploma.work.magnum_opus.ui.common.BaseActivity
import diploma.work.magnum_opus.ui.common.pressAnimation
import diploma.work.magnum_opus.ui.viewmodel.RepetitionData
import diploma.work.magnum_opus.ui.viewmodel.RepetitionViewModel
import diploma.work.magnum_opus.ui.viewmodel.UiEvent
import diploma.work.magnum_opus.ui.viewmodel.UiState
import kotlinx.coroutines.launch
import java.util.Locale

class RepetitionActivity : BaseActivity<ActivityRepetitionBinding>() {

    private val viewModel: RepetitionViewModel by lazy {
        val id = intent.getLongExtra(RepetitionViewModel.KEY_MATERIAL_ID, RepetitionViewModel.INVALID_ID)
        ViewModelProvider(
            this,
            AppSavedStateViewModelFactory { handle ->
                handle[RepetitionViewModel.KEY_MATERIAL_ID] = id
                RepetitionViewModel(
                    materialRepository = MaterialRepository.getInstance(application),
                    intervalsRepository = IntervalsRepository(application),
                    repetitionRepository = RepetitionRepository(application),
                    alarmScheduler = AlarmScheduler(application),
                    aiEvaluationRepository = AiEvaluationRepository.getInstance(application),
                    savedStateHandle = handle,
                )
            },
        )[RepetitionViewModel::class.java]
    }

    // На экране есть поле ввода ответа — учитываем высоту клавиатуры.
    override val imeAware: Boolean = true

    override fun createBinding(layoutInflater: LayoutInflater): ActivityRepetitionBinding =
        ActivityRepetitionBinding.inflate(layoutInflater)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Уведомление о повторении больше не нужно — экран открыт.
        // Будильник не отменяем: экран могли открыть вручную до его срабатывания.
        val id = intent.getLongExtra(RepetitionViewModel.KEY_MATERIAL_ID, RepetitionViewModel.INVALID_ID)
        if (id != RepetitionViewModel.INVALID_ID) {
            AlarmScheduler(application).cancelNotification(id)
        }

        with(binding) {
            repShowHide.setOnClickListener {
                it.pressAnimation()
                viewModel.toggleHide()
            }
            repSb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    viewModel.setValuation(progress)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
            repBtnEnd.setOnClickListener {
                it.pressAnimation()
                viewModel.complete()
            }
            repBtnLeft.setOnClickListener {
                it.pressAnimation()
                finish()
            }
            repBtnAi.setOnClickListener {
                it.pressAnimation()
                viewModel.evaluateWithAi()
            }
            // Синхронизируем ввод ответа со состоянием ViewModel (кнопка ИИ активна при непустом ответе).
            repAnswerEt.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    viewModel.setUserAnswer(s?.toString().orEmpty())
                }
            })
        }

        observeState()
        observeEvents()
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

    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is UiEvent.Finish -> finish()
                        is UiEvent.Success -> Toast.makeText(
                            this@RepetitionActivity,
                            event.messageRes,
                            Toast.LENGTH_SHORT,
                        ).show()

                        is UiEvent.Failure -> Toast.makeText(
                            this@RepetitionActivity,
                            event.messageRes,
                            Toast.LENGTH_SHORT,
                        ).show()

                        else -> Unit
                    }
                }
            }
        }
    }

    private var errorShown = false

    private fun renderError(messageRes: Int) {
        if (errorShown) return
        errorShown = true
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun renderContent(data: RepetitionData) {
        with(binding) {
            repTitle.text = data.material.title
            repMultiLineTextView.text = data.material.content
            repHt.text = getString(R.string.repetition_hint, data.material.title)
            repSbTv.text = String.format(Locale.getDefault(), "%d", data.valuation)
            repBtnEnd.isEnabled = !data.isCompleting
            // Кнопка ИИ активна, когда есть ответ и не идёт запрос к серверу.
            repBtnAi.isEnabled = !data.isEvaluating && data.userAnswer.isNotBlank()
            // Восстанавливаем позицию шкалы (например, после оценки ИИ или поворота экрана).
            if (repSb.progress != data.valuation) {
                repSb.progress = data.valuation
            }
            // Восстанавливаем ответ после поворота экрана; при вводе текста не трогаем (курсор не сбивается).
            if (repAnswerEt.text.toString() != data.userAnswer) {
                repAnswerEt.setText(data.userAnswer)
            }
            val src = if (data.isHide) R.drawable.ic_eye_crossed else R.drawable.ic_eye
            repShowHide.setImageDrawable(
                AppCompatResources.getDrawable(this@RepetitionActivity, src),
            )
            repContent.visibility = if (data.isHide) View.INVISIBLE else View.VISIBLE
            rephintT.visibility = if (data.isHide) View.VISIBLE else View.INVISIBLE
        }
    }
}

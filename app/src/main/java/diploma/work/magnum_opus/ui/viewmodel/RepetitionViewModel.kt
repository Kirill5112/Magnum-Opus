package diploma.work.magnum_opus.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.ai.AiEvaluationRepository
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.domain.model.NextRepetition
import diploma.work.magnum_opus.domain.model.RepetitionPlanner
import diploma.work.magnum_opus.domain.model.StudyMaterial
import diploma.work.magnum_opus.service.AlarmScheduler
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Данные экрана повторения.
 */
data class RepetitionData(
    val material: StudyMaterial,
    /** Текущая оценка, выставленная пользователем (0–10). */
    val valuation: Int = 0,
    /** Скрыт ли контент материала. */
    val isHide: Boolean = true,
    /** Идёт сохранение оценки — защита от повторного нажатия. */
    val isCompleting: Boolean = false,
    /** Свободный ответ пользователя для оценки ИИ. */
    val userAnswer: String = "",
    /** Идёт запрос к ИИ-серверу. */
    val isEvaluating: Boolean = false,
)

/**
 * ViewModel экрана повторения: хранит состояние скрытия контента, оценку,
 * свободный ответ для ИИ и процесс сохранения результата повторения.
 */
class RepetitionViewModel(
    private val materialRepository: MaterialRepository,
    private val intervalsRepository: IntervalsRepository,
    private val repetitionRepository: RepetitionRepository,
    private val alarmScheduler: AlarmScheduler,
    private val aiEvaluationRepository: AiEvaluationRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val materialId: Long = savedStateHandle.get<Long>(KEY_MATERIAL_ID) ?: INVALID_ID

    private val _state = MutableStateFlow<UiState<RepetitionData>>(UiState.Loading)
    val state: StateFlow<UiState<RepetitionData>> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            _state.value = if (materialId == INVALID_ID) {
                UiState.Error(R.string.error_no_id)
            } else {
                val material = materialRepository.getMaterialById(materialId)
                when {
                    material == null -> UiState.Error(R.string.material_not_found)
                    material.isCompleted -> UiState.Error(R.string.repetition_already_completed)
                    else -> UiState.Content(RepetitionData(material))
                }
            }
        }
    }

    /** Переключает видимость контента материала. */
    fun toggleHide() {
        updateData { it.copy(isHide = !it.isHide) }
    }

    fun setValuation(value: Int) {
        updateData { it.copy(valuation = value) }
    }

    /** Сохраняет свободный ответ пользователя (для оценки ИИ). */
    fun setUserAnswer(text: String) {
        updateData { it.copy(userAnswer = text) }
    }

    /**
     * Отправляет свободный ответ пользователя на ИИ-сервер (FRIDA-Decisions).
     * При успехе подставляет полученную оценку в шкалу; при ошибке сообщает
     * пользователю — ручная оценка остаётся доступной.
     */
    fun evaluateWithAi() {
        val content = _state.value as? UiState.Content ?: return
        if (content.data.isEvaluating) return
        val answer = content.data.userAnswer
        if (answer.isBlank()) {
            viewModelScope.launch { _events.send(UiEvent.Failure(R.string.ai_answer_empty)) }
            return
        }
        updateData { it.copy(isEvaluating = true) }
        viewModelScope.launch {
            try {
                aiEvaluationRepository.evaluate(
                    materialTitle = content.data.material.title,
                    materialContent = content.data.material.content,
                    userAnswer = answer,
                    maxScore = MAX_VALUATION,
                ).onSuccess { evaluation ->
                    val score = evaluation.score.coerceIn(0, MAX_VALUATION)
                    updateData { it.copy(valuation = score) }
                    _events.send(UiEvent.Success(R.string.ai_evaluation_done))
                }.onFailure {
                    _events.send(UiEvent.Failure(R.string.ai_evaluation_failed))
                }
            } finally {
                updateData { it.copy(isEvaluating = false) }
            }
        }
    }

    /**
     * Записывает оценку повторения и создаёт следующее повторение,
     * либо помечает материал завершённым.
     */
    fun complete() {
        val content = _state.value as? UiState.Content ?: return
        if (content.data.isCompleting) return
        updateData { it.copy(isCompleting = true) }
        viewModelScope.launch {
            try {
                val material = content.data.material
                val repetition = repetitionRepository.getLastRepetition(materialId)
                if (repetition == null) {
                    _events.send(UiEvent.Failure(R.string.repetition_not_found))
                    return@launch
                }
                repetition.timestamp = System.currentTimeMillis()
                repetition.valuation = content.data.valuation
                repetitionRepository.updateRepetition(repetition)

                val quantity = intervalsRepository.getQuantity(material.intervalsId)
                val delay = intervalsRepository.getIntervalDelay(material.intervalsId, repetition.number + 1)
                val plan = RepetitionPlanner.plan(
                    materialId = repetition.materialId,
                    currentNumber = repetition.number,
                    quantity = quantity,
                    nextDelayMinutes = delay,
                    now = System.currentTimeMillis(),
                )
                when (plan) {
                    is NextRepetition.Completed -> {
                        _events.send(UiEvent.Success(R.string.last_repetition_completed))
                        materialRepository.updateMaterial(material.copy(isCompleted = true))
                        // Материал завершён — будильник и уведомление больше не нужны.
                        alarmScheduler.cancelAlarm(materialId)
                        _events.send(UiEvent.Finish)
                    }

                    is NextRepetition.MissingDelay -> _events.send(UiEvent.Failure(R.string.next_delay_missing))

                    is NextRepetition.Scheduled -> {
                        val newRepetition = plan.repetition
                        if (repetitionRepository.saveRepetition(newRepetition) == null) {
                            _events.send(UiEvent.Failure(R.string.next_repetition_schedule_failed))
                        } else {
                            alarmScheduler.setAlarm(newRepetition.materialId, newRepetition.timestamp)
                            _events.send(UiEvent.Finish)
                        }
                    }
                }
            } finally {
                updateData { it.copy(isCompleting = false) }
            }
        }
    }

    private fun updateData(update: (RepetitionData) -> RepetitionData) {
        val current = _state.value as? UiState.Content ?: return
        _state.value = UiState.Content(update(current.data))
    }

    companion object {
        /** Ключ для передачи id материала через SavedStateHandle. */
        const val KEY_MATERIAL_ID = "EXTRA_ID_LONG"
        const val INVALID_ID = -1L

        /** Верхняя граница шкалы оценки (совпадает с `max` SeekBar и сервером). */
        const val MAX_VALUATION = 10
    }
}

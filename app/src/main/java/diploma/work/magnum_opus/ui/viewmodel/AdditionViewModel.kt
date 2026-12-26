package diploma.work.magnum_opus.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.domain.model.Intervals
import diploma.work.magnum_opus.domain.model.Repetition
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
 * Состояние экрана создания/редактирования материала.
 */
data class AdditionUiState(
    val materialId: Long? = null,
    val title: String = "",
    val content: String = "",
    val intervals: List<Intervals> = emptyList(),
    val selectedIntervalsId: Long = 1L,
    val isEditMode: Boolean = false,
    val isCompleted: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
)

/**
 * ViewModel экрана создания/редактирования материала.
 *
 * Держит введённые пользователем поля, выбранный набор интервалов и флаг
 * сохранения, чтобы состояние переживало поворот экрана.
 */
class AdditionViewModel(
    private val materialRepository: MaterialRepository,
    private val intervalsRepository: IntervalsRepository,
    private val repetitionRepository: RepetitionRepository,
    private val alarmScheduler: AlarmScheduler,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _state = MutableStateFlow(AdditionUiState())
    val state: StateFlow<AdditionUiState> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    private val materialId: Long? = savedStateHandle.get<Long>(KEY_MATERIAL_ID)
        ?.takeIf { it != INVALID_ID }

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val intervals = intervalsRepository.getIntervalsList()
            val material = materialId?.let { materialRepository.getMaterialById(it) }
            _state.update { current ->
                current.copy(
                    materialId = material?.id,
                    title = material?.title ?: current.title,
                    content = material?.content ?: current.content,
                    intervals = intervals,
                    selectedIntervalsId = material?.intervalsId
                        ?: intervals.firstOrNull()?.id
                        ?: DEFAULT_INTERVALS_ID,
                    isEditMode = material != null,
                    isCompleted = material?.isCompleted ?: false,
                    isLoading = false,
                )
            }
        }
    }

    fun onTitleChange(value: String) {
        _state.update { it.copy(title = value) }
    }

    fun onContentChange(value: String) {
        _state.update { it.copy(content = value) }
    }

    fun onIntervalsSelected(id: Long) {
        _state.update { it.copy(selectedIntervalsId = id) }
    }

    /** Сохраняет новый материал или обновляет существующий. */
    fun save() {
        val current = _state.value
        if (current.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true) }
            try {
                val material = StudyMaterial(
                    id = current.materialId,
                    intervalsId = current.selectedIntervalsId,
                    title = current.title,
                    content = current.content,
                    createdAt = System.currentTimeMillis(),
                    isCompleted = current.isCompleted,
                )
                if (current.materialId == null) {
                    saveNewMaterial(material)
                } else {
                    updateExistingMaterial(material)
                }
            } finally {
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun saveNewMaterial(material: StudyMaterial) {
        val id = materialRepository.saveMaterial(material)
        if (id == null) {
            _events.send(UiEvent.Failure(R.string.material_save_failed))
            return
        }
        val delay = intervalsRepository.getIntervalDelay(material.intervalsId, 1)
        if (delay == null) {
            _events.send(UiEvent.Failure(R.string.first_delay_missing))
            return
        }
        val triggerTime = System.currentTimeMillis() + delay * 60 * 1000
        val repetition = Repetition(
            materialId = id,
            number = 1,
            timestamp = triggerTime,
            valuation = -1,
        )
        if (repetitionRepository.saveRepetition(repetition) == null) {
            _events.send(UiEvent.Failure(R.string.first_repetition_create_failed))
            return
        }
        alarmScheduler.setAlarm(id, triggerTime)
        _events.send(UiEvent.Finish)
    }

    private suspend fun updateExistingMaterial(material: StudyMaterial) {
        val updated = materialRepository.updateMaterial(material)
        if (!updated) {
            _events.send(UiEvent.Failure(R.string.material_update_failed))
            return
        }
        _events.send(UiEvent.Finish)
    }

    companion object {
        /** Ключ для передачи id редактируемого материала через SavedStateHandle. */
        const val KEY_MATERIAL_ID = "EXTRA_ID_LONG"
        const val INVALID_ID = -1L
        private const val DEFAULT_INTERVALS_ID = 1L
    }
}

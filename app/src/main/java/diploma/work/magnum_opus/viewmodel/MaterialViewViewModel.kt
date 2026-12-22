package diploma.work.magnum_opus.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.data.repository.RepetitionRepository
import diploma.work.magnum_opus.item.ItemOfRepetitionAdapter
import diploma.work.magnum_opus.model.StudyMaterial
import diploma.work.magnum_opus.service.AlarmScheduler
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Данные экрана просмотра материала.
 */
data class MaterialViewData(
    val material: StudyMaterial,
    val repetitions: List<ItemOfRepetitionAdapter>
)

/**
 * ViewModel экрана просмотра материала.
 *
 * id материала берётся из [SavedStateHandle], поэтому экран переживает
 * поворот и восстановление процесса.
 */
class MaterialViewViewModel(
    private val materialRepository: MaterialRepository,
    private val repetitionRepository: RepetitionRepository,
    private val alarmScheduler: AlarmScheduler,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val materialId: Long = savedStateHandle.get<Long>(KEY_MATERIAL_ID) ?: INVALID_ID

    private val _state = MutableStateFlow<UiState<MaterialViewData>>(UiState.Loading)
    val state: StateFlow<UiState<MaterialViewData>> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    init {
        if (materialId == INVALID_ID) {
            _state.value = UiState.Error(R.string.error_no_id)
        } else {
            viewModelScope.launch {
                combine(
                    materialRepository.observeMaterial(materialId),
                    repetitionRepository.observeRepetitions(materialId)
                ) { material, repetitions ->
                    if (material == null) {
                        UiState.Error(R.string.material_not_found)
                    } else {
                        UiState.Content(MaterialViewData(material, repetitions))
                    }
                }.collect { _state.value = it }
            }
        }
    }

    /** Удаляет материал и его напоминание. */
    fun delete() {
        if (materialId == INVALID_ID) return
        viewModelScope.launch {
            materialRepository.deleteMaterial(materialId)
            alarmScheduler.cancelAlarm(materialId)
            _events.send(UiEvent.Finish)
        }
    }

    /** Обрабатывает выбор «Редактировать»: завершённый материал не редактируется. */
    fun onEditRequested() {
        val material = (_state.value as? UiState.Content)?.data?.material ?: return
        if (material.isCompleted) {
            viewModelScope.launch {
                _events.send(UiEvent.Failure(R.string.material_repetition_completed))
            }
            return
        }
        viewModelScope.launch {
            _events.send(UiEvent.OpenEdit(materialId))
        }
    }

    companion object {
        /** Ключ для передачи id материала через SavedStateHandle. */
        const val KEY_MATERIAL_ID = "EXTRA_ID_LONG"
        const val INVALID_ID = -1L
    }
}
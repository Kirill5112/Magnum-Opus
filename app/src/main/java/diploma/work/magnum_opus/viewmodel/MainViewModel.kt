package diploma.work.magnum_opus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.preferences.PreferencesRepository
import diploma.work.magnum_opus.data.repository.MaterialRepository
import diploma.work.magnum_opus.item.ItemOfMaterialAdapter
import diploma.work.magnum_opus.model.MaterialSort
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
 * Состояние главного экрана: список материалов, режим множественного выбора
 * и текущие параметры фильтра/сортировки.
 */
data class MainUiState(
    val items: List<ItemOfMaterialAdapter> = emptyList(),
    /** Id выделенных материалов. Хранятся по id, а не по позиции. */
    val selectedIds: Set<Long> = emptySet(),
    val isSelectionMode: Boolean = false,
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
    val completedIsHide: Boolean = false,
    val sortId: Int = MaterialSort.ID_SORT_DATE,
    val sortIsIncreasing: Boolean = true
) {
    val selectedCount: Int get() = selectedIds.size
    val isEmpty: Boolean get() = items.isEmpty()
}

/**
 * ViewModel главного экрана.
 *
 * Хранит список материалов, режим выбора и параметры фильтра/сортировки,
 * чтобы всё это переживало поворот экрана и пересоздание Activity.
 */
class MainViewModel(
    private val materialRepository: MaterialRepository,
    private val alarmScheduler: AlarmScheduler,
    private val preferences: PreferencesRepository
) : ViewModel() {

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    private val selection = MultiSelection()

    init {
        viewModelScope.launch {
            materialRepository.observeMaterialItems().collect { items ->
                // Выделенные id, которых больше нет в списке, сбрасываются.
                selection.retainAll(items.mapTo(mutableSetOf()) { it.id })
                _state.update { current ->
                    current.copy(
                        items = items,
                        isLoading = false,
                        selectedIds = selection.selectedIds,
                        isSelectionMode = selection.isSelectionMode
                    )
                }
            }
        }
        viewModelScope.launch {
            preferences.completedIsHide.collect { value ->
                _state.update { it.copy(completedIsHide = value) }
            }
        }
        viewModelScope.launch {
            preferences.sortId.collect { value -> _state.update { it.copy(sortId = value) } }
        }
        viewModelScope.launch {
            preferences.sortIsIncreasing.collect { value ->
                _state.update { it.copy(sortIsIncreasing = value) }
            }
        }
    }

    /** Просит репозиторий перечитать список (вызывается при возврате на экран). */
    fun refresh() {
        materialRepository.refresh()
    }

    /** Переключает материал в режиме выбора. */
    fun toggleSelection(id: Long) {
        selection.toggle(id)
        publishSelection()
    }

    fun clearSelection() {
        selection.clear()
        publishSelection()
    }

    private fun publishSelection() {
        _state.update {
            it.copy(
                selectedIds = selection.selectedIds,
                isSelectionMode = selection.isSelectionMode
            )
        }
    }

    /** Удаляет все выделенные материалы вместе с их напоминаниями. */
    fun deleteSelected() {
        val ids = _state.value.selectedIds
        if (ids.isEmpty() || _state.value.isDeleting) return
        viewModelScope.launch {
            _state.update { it.copy(isDeleting = true) }
            try {
                ids.forEach { id ->
                    materialRepository.deleteMaterial(id)
                    alarmScheduler.cancelAlarm(id)
                }
            } catch (e: Exception) {
                _events.send(UiEvent.Failure(R.string.material_delete_failed))
            } finally {
                selection.clear()
                _state.update {
                    it.copy(
                        isDeleting = false,
                        selectedIds = selection.selectedIds,
                        isSelectionMode = selection.isSelectionMode
                    )
                }
            }
        }
    }

    fun setCompletedIsHide(value: Boolean) {
        preferences.setCompletedIsHide(value)
    }

    fun setSortId(value: Int) {
        preferences.setSortId(value)
    }

    /**
     * Обрабатывает выбор пункта сортировки: если выбрана та же сортировка —
     * меняется направление, иначе направление сбрасывается на возрастание.
     */
    fun onSortSelected(id: Int) {
        val current = _state.value
        if (current.sortId == id) {
            preferences.setSortIsIncreasing(!current.sortIsIncreasing)
        } else {
            preferences.setSortId(id)
            preferences.setSortIsIncreasing(true)
        }
    }
}
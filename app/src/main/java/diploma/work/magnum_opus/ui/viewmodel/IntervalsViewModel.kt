package diploma.work.magnum_opus.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.domain.MultiSelection
import diploma.work.magnum_opus.domain.model.Intervals
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Состояние экрана со списками наборов интервалов.
 */
data class IntervalsUiState(
    val items: List<Intervals> = emptyList(),
    /** Id выделенных наборов. Хранятся по id, а не по позиции. */
    val selectedIds: Set<Long> = emptySet(),
    val isSelectionMode: Boolean = false,
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
) {
    val selectedCount: Int get() = selectedIds.size
}

/**
 * ViewModel экрана наборов интервалов: список наборов, режим выбора и операции
 * создания/удаления.
 */
class IntervalsViewModel(private val intervalsRepository: IntervalsRepository) : ViewModel() {

    private val _state = MutableStateFlow(IntervalsUiState())
    val state: StateFlow<IntervalsUiState> = _state.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    /** Базовый набор интервалов выделять нельзя. */
    private val selection = MultiSelection(isSelectable = { it != BASE_INTERVALS_ID })

    init {
        viewModelScope.launch {
            intervalsRepository.observeIntervals().collect { items ->
                selection.retainAll(items.mapTo(mutableSetOf()) { it.id })
                _state.update { current ->
                    current.copy(
                        items = items,
                        isLoading = false,
                        selectedIds = selection.selectedIds,
                        isSelectionMode = selection.isSelectionMode,
                    )
                }
            }
        }
    }

    /** Переключает набор в режиме выбора. */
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
                isSelectionMode = selection.isSelectionMode,
            )
        }
    }

    /** Удаляет выделенные наборы; наборы, используемые материалами, не удаляются. */
    fun deleteSelected() {
        val ids = _state.value.selectedIds
        if (ids.isEmpty() || _state.value.isDeleting) return
        viewModelScope.launch {
            _state.update { it.copy(isDeleting = true) }
            var hasInUse = false
            ids.forEach { id ->
                if (!intervalsRepository.deleteIntervals(id)) hasInUse = true
            }
            if (hasInUse) _events.send(UiEvent.Failure(R.string.intervals_in_use))
            selection.clear()
            _state.update {
                it.copy(
                    isDeleting = false,
                    selectedIds = selection.selectedIds,
                    isSelectionMode = selection.isSelectionMode,
                )
            }
        }
    }

    /** Создаёт набор интервалов с первой задержкой и открывает его экран. */
    fun createIntervals(title: String) {
        viewModelScope.launch {
            val id = intervalsRepository.saveIntervals(title, null)
            if (id == null) {
                _events.send(UiEvent.Failure(R.string.intervals_create_failed))
                return@launch
            }
            intervalsRepository.saveInter(id, 1, 0L)
            _events.send(UiEvent.OpenIntervalsView(id))
        }
    }

    companion object {
        /** Набор интервалов, создаваемый при первом запуске приложения. */
        const val BASE_INTERVALS_ID = 1L
        const val KEY_INTERVALS_ID = "EXTRA_INTERVALS_ID_LONG"
    }
}

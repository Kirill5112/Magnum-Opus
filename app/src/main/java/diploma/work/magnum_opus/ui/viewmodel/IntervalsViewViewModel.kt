package diploma.work.magnum_opus.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import diploma.work.magnum_opus.R
import diploma.work.magnum_opus.data.repository.IntervalsRepository
import diploma.work.magnum_opus.domain.model.Intervals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Данные экрана набора интервалов.
 */
data class IntervalsViewData(
    val intervals: Intervals,
    /** Задержки в минутах, по порядку. */
    val delays: List<Long>,
)

/**
 * ViewModel экрана редактирования задержек конкретного набора интервалов.
 *
 * Список задержек хранится в ViewModel, поэтому переживает поворот экрана.
 */
class IntervalsViewViewModel(private val intervalsRepository: IntervalsRepository, savedStateHandle: SavedStateHandle) : ViewModel() {

    private val intervalsId: Long =
        savedStateHandle.get<Long>(IntervalsViewModel.KEY_INTERVALS_ID) ?: INVALID_ID

    private val _state = MutableStateFlow<UiState<IntervalsViewData>>(UiState.Loading)
    val state: StateFlow<UiState<IntervalsViewData>> = _state.asStateFlow()

    init {
        if (intervalsId == INVALID_ID) {
            _state.value = UiState.Error(R.string.error_no_id)
        } else {
            viewModelScope.launch {
                val intervals = intervalsRepository.getIntervalsObject(intervalsId)
                _state.value = if (intervals == null) {
                    UiState.Error(R.string.intervals_not_found)
                } else {
                    UiState.Content(
                        IntervalsViewData(
                            intervals = intervals,
                            delays = intervalsRepository.getDelayList(intervalsId),
                        ),
                    )
                }
            }
        }
    }

    /** Добавляет новую задержку по умолчанию и сохраняет её. */
    fun addDelay() {
        val current = _state.value as? UiState.Content ?: return
        val number = current.data.delays.size + 1
        updateData {
            it.copy(
                delays = it.delays + NEW_DELAY_MINUTES,
                intervals = it.intervals.copy(quantity = number),
            )
        }
        viewModelScope.launch {
            intervalsRepository.saveInter(intervalsId, number, NEW_DELAY_MINUTES)
        }
    }

    /** Удаляет задержку с указанным 1-based номером. */
    fun deleteInter(number: Int) {
        val current = _state.value as? UiState.Content ?: return
        if (number < 1 || number > current.data.delays.size) return
        updateData {
            it.copy(
                delays = it.delays.toMutableList().apply { removeAt(number - 1) },
                intervals = it.intervals.copy(quantity = it.delays.size - 1),
            )
        }
        viewModelScope.launch {
            intervalsRepository.deleteIntervalDelay(intervalsId, number)
        }
    }

    /** Сохраняет изменённую задержку (в минутах). */
    fun saveInter(number: Int, delay: Long) {
        val current = _state.value as? UiState.Content ?: return
        if (number < 1 || number > current.data.delays.size) return
        updateData {
            it.copy(delays = it.delays.toMutableList().apply { set(number - 1, delay) })
        }
        viewModelScope.launch {
            intervalsRepository.saveInter(intervalsId, number, delay)
        }
    }

    private fun updateData(update: (IntervalsViewData) -> IntervalsViewData) {
        val current = _state.value as? UiState.Content ?: return
        _state.value = UiState.Content(update(current.data))
    }

    companion object {
        const val INVALID_ID = -1L

        /** Задержка, добавляемая новой строкой, в минутах. */
        const val NEW_DELAY_MINUTES = 30L
    }
}

package diploma.work.magnum_opus.ui.viewmodel

/**
 * Состояние экрана: загрузка, данные или ошибка.
 *
 * Используется экранами, которые загружают данные асинхронно
 * (материал, набор интервалов, экран повторения).
 */
sealed interface UiState<out T> {

    /** Данные загружаются. */
    data object Loading : UiState<Nothing>

    /** Данные успешно загружены. */
    data class Content<out T>(val data: T) : UiState<T>

    /** Что-то пошло не так или данные не найдены. */
    data class Error(val messageRes: Int) : UiState<Nothing>
}

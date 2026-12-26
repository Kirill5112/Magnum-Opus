package diploma.work.magnum_opus.ui.viewmodel

/**
 * Одноразовые события экрана (успех/ошибка операции, навигация, закрытие экрана).
 *
 * В отличие от состояния событие не должно переигрываться при повороте экрана,
 * поэтому экраны потребляют их через [androidx.lifecycle.Lifecycle.State.STARTED]-подписку.
 * Строки передаются идентификатором ресурса, чтобы ViewModel не зависела от `Context`.
 */
sealed interface UiEvent {

    /** Операция выполнена успешно. */
    data class Success(val messageRes: Int) : UiEvent

    /** Операция завершилась ошибкой. */
    data class Failure(val messageRes: Int) : UiEvent

    /** Нужно открыть экран редактирования материала. */
    data class OpenEdit(val materialId: Long) : UiEvent

    /** Нужно открыть экран набора интервалов. */
    data class OpenIntervalsView(val intervalsId: Long) : UiEvent

    /** Экран больше не нужен, можно вызвать `finish()`. */
    data object Finish : UiEvent

    /** Нужно обновить данные на экране. */
    data object Refresh : UiEvent
}

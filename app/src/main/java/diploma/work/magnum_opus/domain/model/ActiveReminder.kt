package diploma.work.magnum_opus.domain.model

/**
 * Активное напоминание: незавершённый материал, у которого последнее повторение
 * ещё не оценено. Используется для перепланирования будильников после перезагрузки.
 */
data class ActiveReminder(
    val materialId: Long,
    /** Время, на которое должно произойти повторение (мс). */
    val timestamp: Long,
)

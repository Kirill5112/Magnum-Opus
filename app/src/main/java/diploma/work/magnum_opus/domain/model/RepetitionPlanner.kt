package diploma.work.magnum_opus.domain.model

/** Результат расчёта следующего повторения. */
sealed interface NextRepetition {
    /** Материал прошёл все повторения — он завершён. */
    data object Completed : NextRepetition

    /** Следующее повторение не спланировано: для него отсутствует задержка. */
    data class MissingDelay(val number: Int) : NextRepetition

    /** Следующее повторение с временем срабатывания. */
    data class Scheduled(val repetition: Repetition) : NextRepetition
}

/**
 * Чистый расчёт следующего повторения без обращений к БД и часам.
 *
 * Вход: номер текущего повторения, общее количество повторений набора и
 * задержка следующего повторения в минутах. Время срабатывания считается
 * от переданного [now], поэтому функция полностью детерминирована.
 */
object RepetitionPlanner {

    private const val MINUTES_IN_MILLIS = 60 * 1000L
    private const val NOT_VALUED = -1

    fun plan(materialId: Long, currentNumber: Int, quantity: Int, nextDelayMinutes: Long?, now: Long): NextRepetition = when {
        currentNumber >= quantity -> NextRepetition.Completed
        nextDelayMinutes == null -> NextRepetition.MissingDelay(currentNumber + 1)
        else -> NextRepetition.Scheduled(
            Repetition(
                materialId = materialId,
                number = currentNumber + 1,
                timestamp = now + nextDelayMinutes * MINUTES_IN_MILLIS,
                valuation = NOT_VALUED,
            ),
        )
    }
}

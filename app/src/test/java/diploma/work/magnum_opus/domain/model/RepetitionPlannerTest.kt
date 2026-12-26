package diploma.work.magnum_opus.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты чистого расчёта следующего повторения ([RepetitionPlanner]):
 * завершение материала при последнем повторении, создание следующего
 * повторения и обработка отсутствующей задержки.
 */
class RepetitionPlannerTest {

    @Test
    fun plan_lastRepetitionCompletesMaterial() {
        val plan = RepetitionPlanner.plan(
            materialId = 1,
            currentNumber = 3,
            quantity = 3,
            nextDelayMinutes = 60,
            now = 1_000,
        )
        assertEquals("Последнее повторение завершает материал", NextRepetition.Completed, plan)

        val beyond = RepetitionPlanner.plan(1, 5, 3, 60, 1_000)
        assertEquals("Повторение сверх количества — тоже завершение", NextRepetition.Completed, beyond)
    }

    @Test
    fun plan_createsNextRepetition() {
        val plan = RepetitionPlanner.plan(
            materialId = 42,
            currentNumber = 1,
            quantity = 4,
            nextDelayMinutes = 60,
            now = 1_000,
        )
        assertTrue("Ожидалось запланированное повторение", plan is NextRepetition.Scheduled)
        val scheduled = plan as NextRepetition.Scheduled

        assertEquals("Тот же материал", 42L, scheduled.repetition.materialId)
        assertEquals("Номер увеличен", 2, scheduled.repetition.number)
        assertEquals("Время = now + задержка", 3_601_000L, scheduled.repetition.timestamp)
        assertEquals("Новое повторение ещё не оценено", -1, scheduled.repetition.valuation)
    }

    @Test
    fun plan_missingDelayReportsNumber() {
        val plan = RepetitionPlanner.plan(
            materialId = 42,
            currentNumber = 1,
            quantity = 4,
            nextDelayMinutes = null,
            now = 1_000,
        )
        assertEquals("Сообщает номер пропущенного повторения", NextRepetition.MissingDelay(2), plan)
    }
}

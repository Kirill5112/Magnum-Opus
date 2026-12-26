package diploma.work.magnum_opus.data.repository

import diploma.work.magnum_opus.domain.model.Repetition
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepetitionRepositoryTest {

    @Test
    fun saveRepetitionStoresAndReturnsId() = runBlocking {
        val dao = FakeRepetitionDao()
        val repository = RepetitionRepository(dao)

        val id = repository.saveRepetition(Repetition(materialId = 1, number = 1, timestamp = 1000, valuation = -1))

        assertNotNull(id)
        val stored = repository.getLastRepetition(1)
        assertEquals(1, stored?.number)
        assertEquals(1000L, stored?.timestamp)
        assertEquals(-1, stored?.valuation)
    }

    @Test
    fun saveRepetitionReturnsNullWhenInsertFails() = runBlocking {
        val dao = FakeRepetitionDao().apply { insertResult = 0L }
        val repository = RepetitionRepository(dao)

        assertNull(repository.saveRepetition(Repetition(materialId = 1, number = 1, timestamp = 1000, valuation = -1)))
    }

    @Test
    fun updateRepetitionChangesValuation() = runBlocking {
        val dao = FakeRepetitionDao()
        val repository = RepetitionRepository(dao)
        repository.saveRepetition(Repetition(materialId = 1, number = 1, timestamp = 1000, valuation = -1))

        val updated = repository.updateRepetition(
            Repetition(materialId = 1, number = 1, timestamp = 1000, valuation = 7),
        )

        assertTrue(updated)
        assertEquals(7, repository.getLastRepetition(1)?.valuation)
    }

    @Test
    fun updateMissingRepetitionReturnsFalse() = runBlocking {
        val repository = RepetitionRepository(FakeRepetitionDao())

        assertFalse(repository.updateRepetition(Repetition(materialId = 42, number = 1, timestamp = 0, valuation = 5)))
    }

    @Test
    fun getLastRepetitionReturnsHighestNumber() = runBlocking {
        val dao = FakeRepetitionDao()
        val repository = RepetitionRepository(dao)
        repository.saveRepetition(Repetition(materialId = 1, number = 1, timestamp = 1000, valuation = 5))
        repository.saveRepetition(Repetition(materialId = 1, number = 3, timestamp = 3000, valuation = -1))
        repository.saveRepetition(Repetition(materialId = 1, number = 2, timestamp = 2000, valuation = 6))
        repository.saveRepetition(Repetition(materialId = 2, number = 1, timestamp = 9999, valuation = -1))

        assertEquals(3, repository.getLastRepetition(1)?.number)
        assertEquals(9999L, repository.getLastRepetition(2)?.timestamp)
        assertNull(repository.getLastRepetition(3))
    }

    @Test
    fun observeRepetitionsReturnsOnlyCompletedInOrder() = runBlocking {
        val dao = FakeRepetitionDao()
        val repository = RepetitionRepository(dao)
        repository.saveRepetition(Repetition(materialId = 1, number = 2, timestamp = 2000, valuation = 6))
        repository.saveRepetition(Repetition(materialId = 1, number = 1, timestamp = 1000, valuation = 5))
        repository.saveRepetition(Repetition(materialId = 1, number = 3, timestamp = 3000, valuation = -1))

        val completed = repository.observeRepetitions(1).first()

        assertEquals(2, completed.size)
        assertEquals(listOf(1000L, 2000L), completed.map { it.timestamp })
        assertEquals(listOf(5, 6), completed.map { it.valuation })
    }

    @Test
    fun getActiveRemindersSkipsCompletedMaterialsAndEvaluatedRepetitions() = runBlocking {
        val dao = FakeRepetitionDao(isMaterialCompleted = { it == 2L })
        val repository = RepetitionRepository(dao)
        repository.saveRepetition(Repetition(materialId = 1, number = 1, timestamp = 1000, valuation = -1))
        repository.saveRepetition(Repetition(materialId = 2, number = 1, timestamp = 2000, valuation = -1))
        repository.saveRepetition(Repetition(materialId = 3, number = 1, timestamp = 3000, valuation = 5))
        repository.saveRepetition(Repetition(materialId = 4, number = 1, timestamp = 4000, valuation = 5))
        repository.saveRepetition(Repetition(materialId = 4, number = 2, timestamp = 5000, valuation = -1))

        val reminders = repository.getActiveReminders()

        assertEquals(listOf(1L, 4L), reminders.map { it.materialId })
        assertEquals(listOf(1000L, 5000L), reminders.map { it.timestamp })
    }
}

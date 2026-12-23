package diploma.work.magnum_opus.data.repository

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntervalsRepositoryTest {

    @Test
    fun saveIntervalsStoresSetAndReturnsId() = runBlocking {
        val dao = FakeIntervalsDao()
        val repository = IntervalsRepository(dao)

        val id = repository.saveIntervals("Мой набор", "Описание")

        assertEquals(1L, id)
        val stored = repository.getIntervalsObject(1L)
        assertNotNull(stored)
        assertEquals("Мой набор", stored?.title)
        assertEquals("Описание", stored?.desc)
    }

    @Test
    fun saveIntervalsReturnsNullWhenInsertFails() = runBlocking {
        val dao = FakeIntervalsDao().apply { insertResult = 0L }
        val repository = IntervalsRepository(dao)

        assertNull(repository.saveIntervals("Набор", null))
    }

    @Test
    fun saveInterStoresDelayAndUpdatesQuantity() = runBlocking {
        val dao = FakeIntervalsDao()
        val repository = IntervalsRepository(dao)
        val id = repository.saveIntervals("Набор", null)!!

        repository.saveInter(id, 1, 5)
        repository.saveInter(id, 2, 60)

        assertEquals(2, repository.getQuantity(id))
        assertEquals(5L, repository.getIntervalDelay(id, 1))
        assertEquals(60L, repository.getIntervalDelay(id, 2))
        assertEquals(listOf(5L, 60L), repository.getDelayList(id))
    }

    @Test
    fun saveInterOverwritesExistingDelay() = runBlocking {
        val dao = FakeIntervalsDao()
        val repository = IntervalsRepository(dao)
        val id = repository.saveIntervals("Набор", null)!!

        repository.saveInter(id, 1, 5)
        repository.saveInter(id, 1, 15)

        assertEquals(15L, repository.getIntervalDelay(id, 1))
        assertEquals(1, repository.getQuantity(id))
    }

    @Test
    fun deleteIntervalDelayRemovesDelay() = runBlocking {
        val dao = FakeIntervalsDao()
        val repository = IntervalsRepository(dao)
        val id = repository.saveIntervals("Набор", null)!!
        repository.saveInter(id, 1, 5)

        repository.deleteIntervalDelay(id, 1)

        assertNull(repository.getIntervalDelay(id, 1))
        assertEquals(0, repository.getQuantity(id))
    }

    @Test
    fun deleteIntervalsBlockedWhenMaterialUsesSet() = runBlocking {
        val dao = FakeIntervalsDao()
        val repository = IntervalsRepository(dao)
        val id = repository.saveIntervals("Занятый", null)!!
        dao.setMaterialRefs(id, 1)

        assertFalse(repository.deleteIntervals(id))
        assertNotNull(repository.getIntervalsObject(id))
    }

    @Test
    fun deleteIntervalsRemovesUnusedSet() = runBlocking {
        val dao = FakeIntervalsDao()
        val repository = IntervalsRepository(dao)
        val id = repository.saveIntervals("Свободный", null)!!

        assertTrue(repository.deleteIntervals(id))
        assertNull(repository.getIntervalsObject(id))
    }

    @Test
    fun getIntervalsListReturnsAllSets() = runBlocking {
        val dao = FakeIntervalsDao()
        val repository = IntervalsRepository(dao)
        repository.saveIntervals("Первый", null)
        repository.saveIntervals("Второй", null)

        val list = repository.getIntervalsList()

        assertEquals(2, list.size)
        assertEquals(listOf("Первый", "Второй"), list.map { it.title })
    }
}

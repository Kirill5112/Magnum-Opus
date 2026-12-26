package diploma.work.magnum_opus.data.repository

import diploma.work.magnum_opus.data.preferences.PreferencesRepository
import diploma.work.magnum_opus.data.preferences.PreferencesStorage
import diploma.work.magnum_opus.domain.model.MaterialSort
import diploma.work.magnum_opus.domain.model.StudyMaterial
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Хранилище настроек в памяти для тестов [MaterialRepository]. */
private class InMemoryPreferencesStorage : PreferencesStorage {
    private val booleans = mutableMapOf<String, Boolean>()
    private val ints = mutableMapOf<String, Int>()

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue

    override fun getInt(key: String, defaultValue: Int): Int = ints[key] ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) {
        booleans[key] = value
    }

    override fun putInt(key: String, value: Int) {
        ints[key] = value
    }
}

class MaterialRepositoryTest {

    private fun sampleMaterial(id: Long? = null): StudyMaterial = StudyMaterial(
        id = id,
        intervalsId = 1,
        title = "Заголовок",
        content = "Содержимое",
        createdAt = 1000,
        isCompleted = false,
    )

    private fun repository(
        dao: FakeMaterialDao = FakeMaterialDao(),
        preferences: PreferencesRepository = PreferencesRepository(InMemoryPreferencesStorage()),
    ): MaterialRepository = MaterialRepository(dao, preferences)

    @Test
    fun saveMaterialStoresAndReturnsId() = runBlocking {
        val repository = repository()

        val id = repository.saveMaterial(sampleMaterial())

        assertEquals(1L, id)
        val stored = repository.getMaterialById(1L)
        assertNotNull(stored)
        assertEquals("Заголовок", stored?.title)
        assertEquals("Содержимое", stored?.content)
    }

    @Test
    fun saveMaterialReturnsNullWhenInsertFails() = runBlocking {
        val repository = repository(FakeMaterialDao().apply { insertResult = 0L })

        assertNull(repository.saveMaterial(sampleMaterial()))
    }

    @Test
    fun updateMaterialReturnsFalseForMissing() = runBlocking {
        val repository = repository()

        assertFalse(repository.updateMaterial(sampleMaterial(id = 42)))
    }

    @Test
    fun updateMaterialChangesExisting() = runBlocking {
        val repository = repository()
        val id = repository.saveMaterial(sampleMaterial())!!

        val updated = repository.updateMaterial(sampleMaterial(id = id).copy(title = "Новый", isCompleted = true))

        assertTrue(updated)
        val stored = repository.getMaterialById(id)
        assertEquals("Новый", stored?.title)
        assertTrue(stored?.isCompleted == true)
    }

    @Test
    fun deleteMaterialRemovesRow() = runBlocking {
        val repository = repository()
        val id = repository.saveMaterial(sampleMaterial())!!

        repository.deleteMaterial(id)

        assertNull(repository.getMaterialById(id))
    }

    @Test
    fun observeMaterialItemsUsesSortFromPreferences() = runBlocking {
        val dao = FakeMaterialDao()
        val preferences = PreferencesRepository(InMemoryPreferencesStorage())
        val repository = repository(dao, preferences)

        repository.observeMaterialItems().first()
        assertEquals("dateAsc", dao.lastItemsQuery)

        preferences.setSortId(MaterialSort.ID_SORT_NAME)
        preferences.setSortIsIncreasing(false)
        repository.observeMaterialItems().first()
        assertEquals("nameDesc", dao.lastItemsQuery)

        preferences.setSortId(MaterialSort.ID_SORT_TIMESTAMP)
        preferences.setSortIsIncreasing(true)
        repository.observeMaterialItems().first()
        assertEquals("timestampAsc", dao.lastItemsQuery)
    }

    @Test
    fun observeMaterialItemsPassesHideCompleted() = runBlocking {
        val dao = FakeMaterialDao()
        val preferences = PreferencesRepository(InMemoryPreferencesStorage())
        val repository = repository(dao, preferences)

        repository.observeMaterialItems().first()
        assertEquals(false, dao.lastHideCompleted)

        preferences.setCompletedIsHide(true)
        repository.observeMaterialItems().first()
        assertEquals(true, dao.lastHideCompleted)
    }

    @Test
    fun observeMaterialItemsRejectsUnknownSort() {
        val preferences = PreferencesRepository(InMemoryPreferencesStorage())
        val repository = repository(FakeMaterialDao(), preferences)
        preferences.setSortId(99)

        assertThrows(IllegalStateException::class.java) {
            runBlocking { repository.observeMaterialItems().first() }
        }
    }
}

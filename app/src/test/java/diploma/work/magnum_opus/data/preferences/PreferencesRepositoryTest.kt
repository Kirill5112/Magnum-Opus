package diploma.work.magnum_opus.data.preferences

import diploma.work.magnum_opus.domain.model.MaterialSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Хранилище настроек в памяти для юнит-тестов.
 */
private class FakePreferencesStorage : PreferencesStorage {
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

class PreferencesRepositoryTest {

    @Test
    fun defaultsAreUsedWhenStorageIsEmpty() {
        val repository = PreferencesRepository(FakePreferencesStorage())

        assertFalse(repository.completedIsHide.value)
        assertEquals(MaterialSort.ID_SORT_DATE, repository.sortId.value)
        assertTrue(repository.sortIsIncreasing.value)
    }

    @Test
    fun setCompletedIsHideUpdatesFlowAndStorage() {
        val storage = FakePreferencesStorage()
        val repository = PreferencesRepository(storage)

        repository.setCompletedIsHide(true)

        assertTrue(repository.completedIsHide.value)
        assertTrue(storage.getBoolean("completed_is_hide", false))
    }

    @Test
    fun setSortIdUpdatesFlowAndStorage() {
        val storage = FakePreferencesStorage()
        val repository = PreferencesRepository(storage)

        repository.setSortId(MaterialSort.ID_SORT_NAME)

        assertEquals(MaterialSort.ID_SORT_NAME, repository.sortId.value)
        assertEquals(MaterialSort.ID_SORT_NAME, storage.getInt("sort_id", 0))
    }

    @Test
    fun setSortIsIncreasingUpdatesFlowAndStorage() {
        val storage = FakePreferencesStorage()
        val repository = PreferencesRepository(storage)

        repository.setSortIsIncreasing(false)

        assertFalse(repository.sortIsIncreasing.value)
        assertFalse(storage.getBoolean("sort_direction", true))
    }

    @Test
    fun repeatedSameValueDoesNotRewriteStorage() {
        val storage = object : PreferencesStorage {
            var writes = 0
            private val delegate = FakePreferencesStorage()
            override fun getBoolean(key: String, defaultValue: Boolean): Boolean = delegate.getBoolean(key, defaultValue)
            override fun getInt(key: String, defaultValue: Int): Int = delegate.getInt(key, defaultValue)
            override fun putBoolean(key: String, value: Boolean) {
                writes++
                delegate.putBoolean(key, value)
            }

            override fun putInt(key: String, value: Int) {
                writes++
                delegate.putInt(key, value)
            }
        }
        val repository = PreferencesRepository(storage)

        repository.setCompletedIsHide(false)
        repository.setSortId(MaterialSort.ID_SORT_DATE)
        repository.setSortIsIncreasing(true)

        assertEquals(0, storage.writes)
    }
}

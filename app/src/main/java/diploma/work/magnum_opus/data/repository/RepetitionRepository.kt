package diploma.work.magnum_opus.data.repository

import android.content.Context
import diploma.work.magnum_opus.data.db.DatabaseHelper
import diploma.work.magnum_opus.item.ItemOfRepetitionAdapter
import diploma.work.magnum_opus.model.Repetition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class RepetitionRepository(context: Context) {
    private val db = DatabaseHelper.getInstance(context)

    /** Счётчик изменений, чтобы Flow списков перечитывал данные после операций. */
    private val changes = MutableStateFlow(0L)

    suspend fun saveRepetition(repetition: Repetition): Long? {
        val id = withContext(Dispatchers.IO) { db.saveRepetition(repetition) }
        if (id != null) notifyChanged()
        return id
    }

    suspend fun updateRepetition(repetition: Repetition): Boolean {
        val updated = withContext(Dispatchers.IO) { db.updateRepetition(repetition) }
        if (updated) notifyChanged()
        return updated
    }

    suspend fun getLastRepetition(materialId: Long): Repetition? =
        withContext(Dispatchers.IO) { db.getLastRepetition(materialId) }

    suspend fun getRepetitionsList(materialId: Long): List<ItemOfRepetitionAdapter> =
        withContext(Dispatchers.IO) { db.getRepetitionsList(materialId) }

    fun observeRepetitions(materialId: Long): Flow<List<ItemOfRepetitionAdapter>> =
        changes.map {
            withContext(Dispatchers.IO) { db.getRepetitionsList(materialId) }
        }.distinctUntilChanged()

    /** Просит Flow списков перечитать данные. */
    fun refresh() {
        notifyChanged()
    }

    private fun notifyChanged() {
        changes.update { it + 1 }
    }
}

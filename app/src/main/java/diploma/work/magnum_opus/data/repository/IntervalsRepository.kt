package diploma.work.magnum_opus.data.repository

import android.content.Context
import diploma.work.magnum_opus.data.db.DatabaseHelper
import diploma.work.magnum_opus.model.Intervals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class IntervalsRepository(context: Context) {
    private val db = DatabaseHelper.getInstance(context)

    /** Счётчик изменений, чтобы Flow списков перечитывал данные после операций. */
    private val changes = MutableStateFlow(0L)

    fun observeIntervals(): Flow<List<Intervals>> =
        changes.map {
            withContext(Dispatchers.IO) { db.getIntervalsList() }
        }.distinctUntilChanged()

    suspend fun getIntervalsList(): List<Intervals> =
        withContext(Dispatchers.IO) { db.getIntervalsList() }

    suspend fun getIntervalsObject(id: Long): Intervals? =
        withContext(Dispatchers.IO) { db.getIntervalsObject(id) }

    suspend fun getIntervalDelay(id: Long, number: Int): Long? =
        withContext(Dispatchers.IO) { db.getIntervalDelay(id, number) }

    suspend fun getQuantity(id: Long): Int =
        withContext(Dispatchers.IO) { db.getQuantity(id) }

    suspend fun getDelayList(id: Long): MutableList<Long> =
        withContext(Dispatchers.IO) { db.getDelayList(id) }

    fun observeDelays(id: Long): Flow<List<Long>> =
        changes.map {
            withContext(Dispatchers.IO) { db.getDelayList(id) }
        }.distinctUntilChanged()

    suspend fun saveInter(id: Long, number: Int, delay: Long) {
        withContext(Dispatchers.IO) { db.saveInter(id, number, delay) }
        notifyChanged()
    }

    suspend fun deleteIntervalDelay(id: Long, number: Int) {
        withContext(Dispatchers.IO) { db.deleteIntervalDelay(id, number) }
        notifyChanged()
    }

    suspend fun saveIntervals(title: String, desc: String?): Long? {
        val id = withContext(Dispatchers.IO) { db.saveIntervals(title, desc) }
        if (id != null) notifyChanged()
        return id
    }

    suspend fun deleteIntervals(id: Long): Boolean {
        val deleted = withContext(Dispatchers.IO) { db.deleteIntervals(id) }
        if (deleted) notifyChanged()
        return deleted
    }

    /** Просит Flow списков перечитать данные. */
    fun refresh() {
        notifyChanged()
    }

    private fun notifyChanged() {
        changes.update { it + 1 }
    }
}

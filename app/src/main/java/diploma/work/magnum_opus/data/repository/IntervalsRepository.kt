package diploma.work.magnum_opus.data.repository

import android.content.Context
import diploma.work.magnum_opus.data.db.AppDatabase
import diploma.work.magnum_opus.data.db.dao.IntervalsDao
import diploma.work.magnum_opus.data.db.entity.IntervalEntity
import diploma.work.magnum_opus.data.db.entity.IntervalsEntity
import diploma.work.magnum_opus.domain.model.Intervals
import kotlinx.coroutines.flow.Flow

class IntervalsRepository internal constructor(private val intervalsDao: IntervalsDao) {
    constructor(context: Context) : this(AppDatabase.getInstance(context).intervalsDao())

    fun observeIntervals(): Flow<List<Intervals>> = intervalsDao.observeAll()

    suspend fun getIntervalsList(): List<Intervals> = intervalsDao.getAll()

    suspend fun getIntervalsObject(id: Long): Intervals? = intervalsDao.getById(id)

    suspend fun getIntervalDelay(id: Long, number: Int): Long? = intervalsDao.getDelay(id, number)

    suspend fun getQuantity(id: Long): Int = intervalsDao.getQuantity(id)

    suspend fun getDelayList(id: Long): MutableList<Long> = intervalsDao.getDelays(id).toMutableList()

    fun observeDelays(id: Long): Flow<List<Long>> = intervalsDao.observeDelays(id)

    suspend fun saveInter(id: Long, number: Int, delay: Long) {
        intervalsDao.upsertDelay(IntervalEntity(id = id, number = number, delay = delay))
    }

    suspend fun deleteIntervalDelay(id: Long, number: Int) {
        intervalsDao.deleteDelay(id, number)
    }

    suspend fun saveIntervals(title: String, desc: String?): Long? {
        val id = intervalsDao.insert(IntervalsEntity(title = title, desc = desc))
        return id.takeIf { it > 0 }
    }

    /** Удаляет набор; если на него ссылается материал — набор остаётся нетронутым. */
    suspend fun deleteIntervals(id: Long): Boolean {
        if (intervalsDao.countMaterialsUsing(id) > 0) return false
        return intervalsDao.deleteById(id) > 0
    }
}

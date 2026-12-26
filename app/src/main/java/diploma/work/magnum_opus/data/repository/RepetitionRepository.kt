package diploma.work.magnum_opus.data.repository

import android.content.Context
import diploma.work.magnum_opus.data.db.AppDatabase
import diploma.work.magnum_opus.data.db.dao.RepetitionDao
import diploma.work.magnum_opus.data.db.mapper.toEntity
import diploma.work.magnum_opus.data.db.mapper.toModel
import diploma.work.magnum_opus.domain.model.ActiveReminder
import diploma.work.magnum_opus.domain.model.Repetition
import diploma.work.magnum_opus.ui.item.ItemOfRepetitionAdapter
import kotlinx.coroutines.flow.Flow

class RepetitionRepository internal constructor(private val repetitionDao: RepetitionDao) {
    constructor(context: Context) : this(AppDatabase.getInstance(context).repetitionDao())

    suspend fun saveRepetition(repetition: Repetition): Long? {
        val id = repetitionDao.insert(repetition.toEntity())
        return id.takeIf { it > 0 }
    }

    suspend fun updateRepetition(repetition: Repetition): Boolean = repetitionDao.update(repetition.toEntity()) == 1

    suspend fun getLastRepetition(materialId: Long): Repetition? = repetitionDao.getLast(materialId)?.toModel()

    /** Завершённые повторения материала; поток обновляется Room при изменении данных. */
    fun observeRepetitions(materialId: Long): Flow<List<ItemOfRepetitionAdapter>> = repetitionDao.observeCompleted(materialId)

    /** Активные напоминания: незавершённые материалы с неоценённым последним повторением. */
    suspend fun getActiveReminders(): List<ActiveReminder> = repetitionDao.getActiveReminders()
}

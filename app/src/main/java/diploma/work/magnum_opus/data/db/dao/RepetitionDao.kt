package diploma.work.magnum_opus.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import diploma.work.magnum_opus.data.db.entity.RepetitionEntity
import diploma.work.magnum_opus.item.ItemOfRepetitionAdapter
import kotlinx.coroutines.flow.Flow

/**
 * Доступ к повторениям материалов.
 */
@Dao
interface RepetitionDao {

    @Insert
    suspend fun insert(repetition: RepetitionEntity): Long

    @Update
    suspend fun update(repetition: RepetitionEntity): Int

    /** Последнее повторение материала (максимальный номер), либо `null`. */
    @Query("SELECT * FROM repetition WHERE material_id = :materialId ORDER BY number DESC LIMIT 1")
    suspend fun getLast(materialId: Long): RepetitionEntity?

    /** Завершённые повторения материала в порядке возрастания номера. */
    @Query(
        "SELECT timestamp AS timestamp, valuation AS valuation " +
            "FROM repetition " +
            "WHERE material_id = :materialId AND valuation >= 0 " +
            "ORDER BY number"
    )
    fun observeCompleted(materialId: Long): Flow<List<ItemOfRepetitionAdapter>>
}
package diploma.work.magnum_opus.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import diploma.work.magnum_opus.data.db.entity.IntervalEntity
import diploma.work.magnum_opus.data.db.entity.IntervalsEntity
import diploma.work.magnum_opus.domain.model.Intervals
import kotlinx.coroutines.flow.Flow

/**
 * Доступ к наборам интервалов и их задержкам.
 *
 * Количество задержек набора вычисляется запросом `COUNT(*)`, поэтому колонка
 * `quantity` в таблице не хранится.
 */
@Dao
interface IntervalsDao {

    @Query(SELECT_WITH_QUANTITY)
    fun observeAll(): Flow<List<Intervals>>

    @Query(SELECT_WITH_QUANTITY)
    suspend fun getAll(): List<Intervals>

    @Query(SELECT_WITH_QUANTITY + " WHERE i.id = :id")
    suspend fun getById(id: Long): Intervals?

    @Insert
    suspend fun insert(intervals: IntervalsEntity): Long

    /** Количество задержек набора; для неизвестного набора возвращается 0. */
    @Query("SELECT COUNT(*) FROM `interval` WHERE id = :id")
    suspend fun getQuantity(id: Long): Int

    @Query("SELECT delay FROM `interval` WHERE id = :id AND number = :number")
    suspend fun getDelay(id: Long, number: Int): Long?

    @Query("SELECT delay FROM `interval` WHERE id = :id ORDER BY number")
    suspend fun getDelays(id: Long): List<Long>

    @Query("SELECT delay FROM `interval` WHERE id = :id ORDER BY number")
    fun observeDelays(id: Long): Flow<List<Long>>

    /** Вставляет задержку или обновляет её, если строка с такой парой уже есть. */
    @Upsert
    suspend fun upsertDelay(delay: IntervalEntity)

    @Query("DELETE FROM `interval` WHERE id = :id AND number = :number")
    suspend fun deleteDelay(id: Long, number: Int)

    /** Количество материалов, ссылающихся на набор интервалов. */
    @Query("SELECT COUNT(*) FROM material WHERE intervals_id = :id")
    suspend fun countMaterialsUsing(id: Long): Int

    /** Удаляет набор; возвращает количество удалённых строк. */
    @Query("DELETE FROM intervals WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    companion object {
        /** Набор интервалов с вычисленным количеством задержек. */
        private const val SELECT_WITH_QUANTITY = """
            SELECT i.id, i.title, i.`desc`,
                   (SELECT COUNT(*) FROM `interval` WHERE id = i.id) AS quantity
            FROM intervals i
        """
    }
}

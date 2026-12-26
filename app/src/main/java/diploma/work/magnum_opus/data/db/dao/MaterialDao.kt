package diploma.work.magnum_opus.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import diploma.work.magnum_opus.data.db.entity.MaterialEntity
import diploma.work.magnum_opus.ui.item.ItemOfMaterialAdapter
import kotlinx.coroutines.flow.Flow

/**
 * Доступ к материалам.
 *
 * Список материалов для главного экрана строится из последнего повторения каждого
 * материала; сортировка задана отдельными запросами, чтобы не собирать SQL динамически.
 */
@Dao
interface MaterialDao {

    @Query("SELECT * FROM material WHERE id = :id")
    suspend fun getById(id: Long): MaterialEntity?

    @Query("SELECT * FROM material WHERE id = :id")
    fun observeById(id: Long): Flow<MaterialEntity?>

    @Insert
    suspend fun insert(material: MaterialEntity): Long

    @Update
    suspend fun update(material: MaterialEntity): Int

    /** Удаляет материал; возвращает количество удалённых строк. */
    @Query("DELETE FROM material WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query(SELECT_ITEMS + " ORDER BY m.id ASC")
    fun observeItemsByDateAsc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>>

    @Query(SELECT_ITEMS + " ORDER BY m.id DESC")
    fun observeItemsByDateDesc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>>

    @Query(SELECT_ITEMS + " ORDER BY m.title ASC")
    fun observeItemsByNameAsc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>>

    @Query(SELECT_ITEMS + " ORDER BY m.title DESC")
    fun observeItemsByNameDesc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>>

    @Query(SELECT_ITEMS + " ORDER BY r.timestamp ASC")
    fun observeItemsByTimestampAsc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>>

    @Query(SELECT_ITEMS + " ORDER BY r.timestamp DESC")
    fun observeItemsByTimestampDesc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>>

    companion object {
        /**
         * Общий запрос списка материалов: берётся только последнее повторение материала.
         * Фильтр «скрыть завершённые» передаётся параметром [hideCompleted].
         */
        private const val SELECT_ITEMS = """
            SELECT m.id AS id, m.title AS title, r.timestamp AS timestamp, m.is_completed AS isCompleted
            FROM material m
            JOIN repetition r ON m.id = r.material_id
            WHERE r.number = (SELECT MAX(number) FROM repetition WHERE material_id = r.material_id)
            AND (:hideCompleted = 0 OR m.is_completed = 0)
        """
    }
}

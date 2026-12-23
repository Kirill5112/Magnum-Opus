package diploma.work.magnum_opus.data.repository

import android.content.Context
import diploma.work.magnum_opus.data.db.AppDatabase
import diploma.work.magnum_opus.data.db.dao.MaterialDao
import diploma.work.magnum_opus.data.db.mapper.toEntity
import diploma.work.magnum_opus.data.db.mapper.toModel
import diploma.work.magnum_opus.data.preferences.PreferencesRepository
import diploma.work.magnum_opus.item.ItemOfMaterialAdapter
import diploma.work.magnum_opus.model.MaterialSort
import diploma.work.magnum_opus.model.StudyMaterial
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

class MaterialRepository private constructor(context: Context) {
    private val materialDao = AppDatabase.getInstance(context).materialDao()
    private val preferences = PreferencesRepository.getInstance(context)

    suspend fun saveMaterial(material: StudyMaterial): Long? {
        val id = materialDao.insert(material.toEntity())
        return id.takeIf { it > 0 }
    }

    suspend fun updateMaterial(material: StudyMaterial): Boolean =
        materialDao.update(material.toEntity()) == 1

    suspend fun deleteMaterial(id: Long) {
        materialDao.deleteById(id)
    }

    suspend fun getMaterialById(id: Long): StudyMaterial? =
        materialDao.getById(id)?.toModel()

    /**
     * Наблюдает за изменениями материала. Поток обновляется Room при любом
     * изменении таблицы материалов.
     */
    fun observeMaterial(id: Long): Flow<StudyMaterial?> =
        materialDao.observeById(id).map { it?.toModel() }

    /**
     * Наблюдает за списком материалов. Поток обновляется при изменении
     * фильтра/сортировки и при изменении данных в базе.
     */
    fun observeMaterialItems(): Flow<List<ItemOfMaterialAdapter>> =
        combine(
            preferences.completedIsHide,
            preferences.sortId,
            preferences.sortIsIncreasing
        ) { completedIsHide, sortId, sortIsIncreasing ->
            MaterialQuery(completedIsHide, sortId, sortIsIncreasing)
        }.flatMapLatest { query -> materialDao.items(query) }

    private data class MaterialQuery(
        val completedIsHide: Boolean,
        val sortId: Int,
        val sortIsIncreasing: Boolean
    )

    /** Возвращает нужный запрос списка материалов под текущие фильтр и сортировку. */
    private fun MaterialDao.items(query: MaterialQuery): Flow<List<ItemOfMaterialAdapter>> =
        when (query.sortId to query.sortIsIncreasing) {
            (MaterialSort.ID_SORT_DATE to true) -> observeItemsByDateAsc(query.completedIsHide)
            (MaterialSort.ID_SORT_DATE to false) -> observeItemsByDateDesc(query.completedIsHide)
            (MaterialSort.ID_SORT_NAME to true) -> observeItemsByNameAsc(query.completedIsHide)
            (MaterialSort.ID_SORT_NAME to false) -> observeItemsByNameDesc(query.completedIsHide)
            (MaterialSort.ID_SORT_TIMESTAMP to true) -> observeItemsByTimestampAsc(
                query.completedIsHide
            )

            (MaterialSort.ID_SORT_TIMESTAMP to false) -> observeItemsByTimestampDesc(
                query.completedIsHide
            )

            else -> throw IllegalStateException("sortId неверный")
        }

    companion object {
        @Volatile
        private var instance: MaterialRepository? = null

        fun getInstance(context: Context): MaterialRepository =
            instance ?: synchronized(this) {
                instance ?: MaterialRepository(context).also { instance = it }
            }
    }
}
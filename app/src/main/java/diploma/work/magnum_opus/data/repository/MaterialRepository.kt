package diploma.work.magnum_opus.data.repository

import android.content.Context
import diploma.work.magnum_opus.data.db.DatabaseHelper
import diploma.work.magnum_opus.data.preferences.PreferencesRepository
import diploma.work.magnum_opus.item.ItemOfMaterialAdapter
import diploma.work.magnum_opus.model.StudyMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class MaterialRepository private constructor(context: Context) {
    private val db = DatabaseHelper.getInstance(context)
    private val preferences = PreferencesRepository.getInstance(context)

    /** Счётчик изменений, чтобы Flow списка перечитывал данные после операций. */
    private val changes = MutableStateFlow(0L)

    suspend fun saveMaterial(material: StudyMaterial): Long? {
        val id = withContext(Dispatchers.IO) { db.saveMaterial(material) }
        if (id != null) notifyChanged()
        return id
    }

    suspend fun updateMaterial(material: StudyMaterial): Boolean {
        val updated = withContext(Dispatchers.IO) { db.updateMaterial(material) }
        if (updated) notifyChanged()
        return updated
    }

    suspend fun deleteMaterial(id: Long) {
        withContext(Dispatchers.IO) { db.deleteMaterial(id) }
        notifyChanged()
    }

    suspend fun getMaterialById(id: Long): StudyMaterial? =
        withContext(Dispatchers.IO) { db.getMaterialById(id) }

    /**
     * Наблюдает за изменениями материала. Поток обновляется при изменении
     * материала или после вызова [refresh].
     */
    fun observeMaterial(id: Long): Flow<StudyMaterial?> =
        changes.map {
            withContext(Dispatchers.IO) { db.getMaterialById(id) }
        }.distinctUntilChanged()

    /** Загружает список материалов с учётом текущих фильтра и сортировки. */
    suspend fun getMaterialItems(): List<ItemOfMaterialAdapter> =
        withContext(Dispatchers.IO) {
            db.getItemsOfMaterialAdapterList(
                completedIsHide = preferences.completedIsHide.value,
                sortId = preferences.sortId.value,
                sortIsIncreasing = preferences.sortIsIncreasing.value
            )
        }

    private data class MaterialQuery(
        val completedIsHide: Boolean,
        val sortId: Int,
        val sortIsIncreasing: Boolean
    )

    /**
     * Наблюдает за списком материалов. Поток обновляется при изменении
     * фильтра/сортировки и после вызова [refresh] или операций с материалами.
     */
    fun observeMaterialItems(): Flow<List<ItemOfMaterialAdapter>> =
        combine(
            preferences.completedIsHide,
            preferences.sortId,
            preferences.sortIsIncreasing,
            changes
        ) { completedIsHide, sortId, sortIsIncreasing, _ ->
            MaterialQuery(completedIsHide, sortId, sortIsIncreasing)
        }.map { query ->
            withContext(Dispatchers.IO) {
                db.getItemsOfMaterialAdapterList(
                    completedIsHide = query.completedIsHide,
                    sortId = query.sortId,
                    sortIsIncreasing = query.sortIsIncreasing
                )
            }
        }.distinctUntilChanged()

    /** Просит Flow списка перечитать данные (например, при возврате на экран). */
    fun refresh() {
        notifyChanged()
    }

    private fun notifyChanged() {
        changes.update { it + 1 }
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

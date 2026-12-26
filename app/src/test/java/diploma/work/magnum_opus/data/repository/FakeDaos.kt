package diploma.work.magnum_opus.data.repository

import diploma.work.magnum_opus.data.db.dao.IntervalsDao
import diploma.work.magnum_opus.data.db.dao.MaterialDao
import diploma.work.magnum_opus.data.db.dao.RepetitionDao
import diploma.work.magnum_opus.data.db.entity.IntervalEntity
import diploma.work.magnum_opus.data.db.entity.IntervalsEntity
import diploma.work.magnum_opus.data.db.entity.MaterialEntity
import diploma.work.magnum_opus.data.db.entity.RepetitionEntity
import diploma.work.magnum_opus.domain.model.ActiveReminder
import diploma.work.magnum_opus.domain.model.Intervals
import diploma.work.magnum_opus.ui.item.ItemOfMaterialAdapter
import diploma.work.magnum_opus.ui.item.ItemOfRepetitionAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Фейковый [IntervalsDao] в памяти для юнит-тестов. */
internal class FakeIntervalsDao : IntervalsDao {
    private val sets = mutableMapOf<Long, IntervalsEntity>()
    private val delays = mutableMapOf<Pair<Long, Int>, Long>()
    private val materialRefs = mutableMapOf<Long, Int>()
    private var nextId = 1L
    private val version = MutableStateFlow(0)

    /** Если задано — [insert] вернёт это значение, не сохраняя набор. */
    var insertResult: Long? = null

    private fun toModels(): List<Intervals> = sets.values.map { entity ->
        Intervals(
            id = entity.id,
            title = entity.title,
            desc = entity.desc,
            quantity = delays.keys.count { it.first == entity.id },
        )
    }

    private fun delaysFor(id: Long): List<Long> = delays.filterKeys { it.first == id }.entries.sortedBy { it.key.second }.map { it.value }

    override fun observeAll(): Flow<List<Intervals>> = version.map { toModels() }

    override suspend fun getAll(): List<Intervals> = toModels()

    override suspend fun getById(id: Long): Intervals? = toModels().firstOrNull { it.id == id }

    override suspend fun insert(intervals: IntervalsEntity): Long {
        insertResult?.let { return it }
        val id = if (intervals.id == 0L) nextId++ else intervals.id
        sets[id] = intervals.copy(id = id)
        version.value++
        return id
    }

    override suspend fun getQuantity(id: Long): Int = delays.keys.count { it.first == id }

    override suspend fun getDelay(id: Long, number: Int): Long? = delays[id to number]

    override suspend fun getDelays(id: Long): List<Long> = delaysFor(id)

    override fun observeDelays(id: Long): Flow<List<Long>> = version.map { delaysFor(id) }

    override suspend fun upsertDelay(delay: IntervalEntity) {
        delays[delay.id to delay.number] = delay.delay
        version.value++
    }

    override suspend fun deleteDelay(id: Long, number: Int) {
        delays.remove(id to number)
        version.value++
    }

    override suspend fun countMaterialsUsing(id: Long): Int = materialRefs[id] ?: 0

    override suspend fun deleteById(id: Long): Int {
        val removed = sets.remove(id) != null
        if (!removed) return 0
        delays.keys.removeAll { it.first == id }
        version.value++
        return 1
    }

    /** Задаёт количество материалов, ссылающихся на набор (для проверки запрета удаления). */
    fun setMaterialRefs(id: Long, count: Int) {
        materialRefs[id] = count
    }
}

/** Фейковый [RepetitionDao] в памяти для юнит-тестов. */
internal class FakeRepetitionDao(private val isMaterialCompleted: (Long) -> Boolean = { false }) : RepetitionDao {
    private val repetitions = mutableListOf<RepetitionEntity>()
    private val version = MutableStateFlow(0)

    /** Если задано — [insert] вернёт это значение, не сохраняя повторение. */
    var insertResult: Long? = null

    override suspend fun insert(repetition: RepetitionEntity): Long {
        insertResult?.let { return it }
        repetitions.removeAll { it.materialId == repetition.materialId && it.number == repetition.number }
        repetitions.add(repetition)
        version.value++
        return 1L
    }

    override suspend fun update(repetition: RepetitionEntity): Int {
        val index = repetitions.indexOfFirst {
            it.materialId == repetition.materialId && it.number == repetition.number
        }
        if (index < 0) return 0
        repetitions[index] = repetition
        version.value++
        return 1
    }

    override suspend fun getLast(materialId: Long): RepetitionEntity? =
        repetitions.filter { it.materialId == materialId }.maxByOrNull { it.number }

    override fun observeCompleted(materialId: Long): Flow<List<ItemOfRepetitionAdapter>> = version.map {
        repetitions
            .filter { it.materialId == materialId && it.valuation >= 0 }
            .sortedBy { it.number }
            .map { ItemOfRepetitionAdapter(it.timestamp, it.valuation) }
    }

    override suspend fun getActiveReminders(): List<ActiveReminder> = repetitions
        .filter { !isMaterialCompleted(it.materialId) }
        .groupBy { it.materialId }
        .mapNotNull { (materialId, list) ->
            val last = list.maxByOrNull { it.number } ?: return@mapNotNull null
            if (last.valuation == -1) ActiveReminder(materialId, last.timestamp) else null
        }
        .sortedBy { it.timestamp }
}

/** Фейковый [MaterialDao] в памяти для юнит-тестов. */
internal class FakeMaterialDao : MaterialDao {
    private val materials = mutableListOf<MaterialEntity>()
    private var nextId = 1L

    /** Если задано — [insert] вернёт это значение, не сохраняя материал. */
    var insertResult: Long? = null

    /** Имя последнего вызванного запроса списка. */
    var lastItemsQuery: String? = null
        private set

    /** Значение фильтра, переданное в последний запрос списка. */
    var lastHideCompleted: Boolean? = null
        private set

    override suspend fun getById(id: Long): MaterialEntity? = materials.firstOrNull { it.id == id }

    override fun observeById(id: Long): Flow<MaterialEntity?> = flowOf(materials.firstOrNull { it.id == id })

    override suspend fun insert(material: MaterialEntity): Long {
        insertResult?.let { return it }
        val id = if (material.id == 0L) nextId++ else material.id
        materials.add(material.copy(id = id))
        return id
    }

    override suspend fun update(material: MaterialEntity): Int {
        val index = materials.indexOfFirst { it.id == material.id }
        if (index < 0) return 0
        materials[index] = material
        return 1
    }

    override suspend fun deleteById(id: Long): Int = if (materials.removeAll { it.id == id }) 1 else 0

    override fun observeItemsByDateAsc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>> = itemsQuery("dateAsc", hideCompleted)

    override fun observeItemsByDateDesc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>> = itemsQuery("dateDesc", hideCompleted)

    override fun observeItemsByNameAsc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>> = itemsQuery("nameAsc", hideCompleted)

    override fun observeItemsByNameDesc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>> = itemsQuery("nameDesc", hideCompleted)

    override fun observeItemsByTimestampAsc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>> =
        itemsQuery("timestampAsc", hideCompleted)

    override fun observeItemsByTimestampDesc(hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>> =
        itemsQuery("timestampDesc", hideCompleted)

    private fun itemsQuery(name: String, hideCompleted: Boolean): Flow<List<ItemOfMaterialAdapter>> {
        lastItemsQuery = name
        lastHideCompleted = hideCompleted
        return flowOf(emptyList())
    }
}

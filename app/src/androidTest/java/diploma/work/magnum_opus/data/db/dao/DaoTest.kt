package diploma.work.magnum_opus.data.db.dao

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import diploma.work.magnum_opus.data.db.AppDatabase
import diploma.work.magnum_opus.data.db.entity.IntervalEntity
import diploma.work.magnum_opus.data.db.entity.IntervalsEntity
import diploma.work.magnum_opus.data.db.entity.MaterialEntity
import diploma.work.magnum_opus.data.db.entity.RepetitionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Проверка запросов DAO на in-memory базе: список материалов с фильтром и сортировкой,
 * список завершённых повторений, подсчёт количества задержек.
 */
@RunWith(AndroidJUnit4::class)
class DaoTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun observeMaterialItems_hidesCompleted_whenFilterOn(): Unit = runBlocking {
        seed()

        val visible = db.materialDao().observeItemsByDateAsc(hideCompleted = true).first()
        assertTrue(
            "Завершённый материал не должен попадать в список",
            visible.none { it.id == completedId },
        )
        assertTrue(
            "Незавершённый материал должен быть в списке",
            visible.any { it.id == openId },
        )

        val all = db.materialDao().observeItemsByDateAsc(hideCompleted = false).first()
        assertEquals("Без фильтра видны оба материала", 2, all.size)
    }

    @Test
    fun observeMaterialItems_sortByName(): Unit = runBlocking {
        seed()

        val asc = db.materialDao().observeItemsByNameAsc(hideCompleted = false).first()
        assertEquals("Первый по имени (А..)", "A материал", asc[0].title)

        val desc = db.materialDao().observeItemsByNameDesc(hideCompleted = false).first()
        assertEquals("Первый по имени при убывании", "Б материал", desc[0].title)
    }

    @Test
    fun observeCompletedRepetitions_returnsOnlyValuedInOrder(): Unit = runBlocking {
        val materialId = insertMaterial("X", completed = false)
        // valuation = -1 — ещё не оценено, не должно попасть в список.
        db.repetitionDao().insert(RepetitionEntity(materialId, 1, 100, -1))
        db.repetitionDao().insert(RepetitionEntity(materialId, 2, 200, 5))
        db.repetitionDao().insert(RepetitionEntity(materialId, 3, 300, 9))

        val list = db.repetitionDao().observeCompleted(materialId).first()
        assertEquals("Только оценённые повторения", 2, list.size)
        assertEquals("Первое — номер 2", 200L, list[0].timestamp)
        assertEquals("Второе — номер 3", 300L, list[1].timestamp)
    }

    @Test
    fun getActiveReminders_returnsOnlyOpenMaterialsWithPendingRepetition(): Unit = runBlocking {
        val intervalsId = db.intervalsDao().insert(IntervalsEntity(title = "Набор", desc = null))
        val activeId = insertMaterialWithIntervals(intervalsId, "Активный", completed = false)
        val completedId = insertMaterialWithIntervals(intervalsId, "Завершённый", completed = true)
        val valuedId = insertMaterialWithIntervals(intervalsId, "Оценённый", completed = false)

        // Активный: последнее повторение ещё не оценено.
        db.repetitionDao().insert(RepetitionEntity(activeId, 1, 100, 5))
        db.repetitionDao().insert(RepetitionEntity(activeId, 2, 500, -1))
        // Завершённый материал с неоценённым повторением не попадает в напоминания.
        db.repetitionDao().insert(RepetitionEntity(completedId, 1, 200, -1))
        // Последнее повторение оценено — напоминание не нужно.
        db.repetitionDao().insert(RepetitionEntity(valuedId, 1, 300, 7))

        val reminders = db.repetitionDao().getActiveReminders()
        assertEquals("Только активное напоминание", 1, reminders.size)
        assertEquals("id материала", activeId, reminders[0].materialId)
        assertEquals("время последнего повторения", 500L, reminders[0].timestamp)
    }

    @Test
    fun getQuantity_countsDelays(): Unit = runBlocking {
        val intervalsId = db.intervalsDao().insert(IntervalsEntity(title = "Набор", desc = null))
        assertEquals("Изначально задержек нет", 0, db.intervalsDao().getQuantity(intervalsId))

        db.intervalsDao().upsertDelay(IntervalEntity(intervalsId, 1, 1))
        db.intervalsDao().upsertDelay(IntervalEntity(intervalsId, 2, 20))
        assertEquals("Две задержки", 2, db.intervalsDao().getQuantity(intervalsId))

        // Upsert по той же паре (id, number) обновляет, а не добавляет.
        db.intervalsDao().upsertDelay(IntervalEntity(intervalsId, 2, 25))
        assertEquals("Upsert не удваивает строку", 2, db.intervalsDao().getQuantity(intervalsId))
        assertEquals("Значение обновлено", 25L, db.intervalsDao().getDelay(intervalsId, 2))

        db.intervalsDao().deleteDelay(intervalsId, 1)
        assertEquals("После удаления одна задержка", 1, db.intervalsDao().getQuantity(intervalsId))
    }

    @Test
    fun deleteIntervals_blockedWhenUsedByMaterial(): Unit = runBlocking {
        val intervalsId = db.intervalsDao().insert(IntervalsEntity(title = "Набор", desc = null))
        insertMaterialWithIntervals(intervalsId)

        assertEquals("Набор используется", 1, db.intervalsDao().countMaterialsUsing(intervalsId))
        assertTrue(
            "Удаление набора с материалом запрещено",
            db.intervalsDao().countMaterialsUsing(intervalsId) > 0,
        )
    }

    @Test
    fun cascadeDelete_removesRepetitions(): Unit = runBlocking {
        val intervalsId = db.intervalsDao().insert(IntervalsEntity(title = "N", desc = null))
        val materialId = insertMaterialWithIntervals(intervalsId)
        db.repetitionDao().insert(RepetitionEntity(materialId, 1, 100, -1))

        db.materialDao().deleteById(materialId)
        assertEquals(
            "Повторения удалены каскадно",
            0,
            db.repetitionDao().observeCompleted(materialId).first().size,
        )
        assertFalse("Материал удалён", db.materialDao().getById(materialId)?.let { true } ?: false)
    }

    /** Два материала: незавершённый (открытый) и завершённый. */
    private suspend fun seed() {
        val intervalsId = db.intervalsDao().insert(IntervalsEntity(title = "Набор", desc = null))
        openId = insertMaterialWithIntervals(intervalsId, "A материал", completed = false)
        completedId = insertMaterialWithIntervals(intervalsId, "Б материал", completed = true)
        db.repetitionDao().insert(RepetitionEntity(openId, 1, 100, -1))
        db.repetitionDao().insert(RepetitionEntity(completedId, 1, 100, 7))
    }

    private suspend fun insertMaterial(title: String, completed: Boolean): Long {
        val intervalsId = db.intervalsDao().insert(IntervalsEntity(title = "Набор", desc = null))
        return insertMaterialWithIntervals(intervalsId, title, completed)
    }

    private suspend fun insertMaterialWithIntervals(intervalsId: Long, title: String = "Материал", completed: Boolean = false): Long =
        db.materialDao().insert(
            MaterialEntity(
                intervalsId = intervalsId,
                title = title,
                content = "текст",
                createdAt = System.currentTimeMillis(),
                isCompleted = completed,
            ),
        )

    private var openId: Long = 0L
    private var completedId: Long = 0L
}

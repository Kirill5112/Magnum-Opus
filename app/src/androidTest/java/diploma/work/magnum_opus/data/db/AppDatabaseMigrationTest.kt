package diploma.work.magnum_opus.data.db

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Проверка перехода со схемы версии 7 (`SQLiteOpenHelper`) на версию 8 (Room).
 *
 * Создаётся файл базы со старой схемой и данными, затем он открывается через Room
 * с [MIGRATION_7_8]: данные должны сохраниться, триггеры исчезнуть, а количество
 * задержек считаться через `COUNT(*)`.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "migration_storage"

    @After
    fun tearDown() {
        val file = context.getDatabasePath(dbName)
        file.delete()
        context.getDatabasePath("$dbName-journal").delete()
        context.getDatabasePath("$dbName-wal").delete()
        context.getDatabasePath("$dbName-shm").delete()
    }

    @Test
    fun migration7To8_keepsDataAndRemovesTriggers(): Unit = runBlocking {
        // 1. Создаём и наполняем базу со старой схемой в том же файле, который откроет Room.
        val materialId = populateOldDatabase()
        assertEquals("Старая база должна быть версии 7", 7, readUserVersion())
        assertTrue("Триггеры должны быть в старой базе", hasTriggers())

        // 2. Открываем её через Room с миграцией.
        val db = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            dbName,
        )
            .addMigrations(MIGRATION_7_8)
            .build()

        try {
            // Данные материала сохранены.
            val material = db.materialDao().getById(materialId)
            assertNotNull("Материал не сохранился после миграции", material)
            assertEquals("Заголовок материала", "Материал 1", material?.title)
            assertEquals("Набор интервалов", 1L, material?.intervalsId)

            // Повторения сохранены.
            val last = db.repetitionDao().getLast(materialId)
            assertNotNull("Последнее повторение не сохранилось", last)
            assertEquals("Номер последнего повторения", 2, last?.number)
            assertEquals("Оценка последнего повторения", 8, last?.valuation)

            // Количество задержек базового набора считается через COUNT(*).
            val intervals = db.intervalsDao().getAll()
            val base = intervals.first { it.id == 1L }
            assertEquals("Количество задержек базового набора", 4, base.quantity)
            assertEquals("Заголовок базового набора", "Базовый", base.title)

            // Триггеры удалены.
            assertTrue("Триггеры должны быть удалены", !hasTriggers())
            // Схема переведена на версию 8.
            assertEquals("Версия схемы после миграции", 8, readUserVersion())
        } finally {
            db.close()
        }
    }

    @Test
    fun migration7To8_newDatabaseHasNoDataButSeedsOnCreate(): Unit = runBlocking {
        // Пустая база (user_version = 0) должна создаться и получить набор «Базовый».
        val db = Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            dbName,
        )
            .addMigrations(MIGRATION_7_8)
            .addCallback(AppDatabase.seedCallback)
            .build()

        try {
            val intervals = db.intervalsDao().getAll()
            assertEquals("Должен быть ровно один набор", 1, intervals.size)
            assertEquals("Это базовый набор", 1L, intervals[0].id)
            assertEquals("Задержек базового набора", 4, intervals[0].quantity)
            assertNull("Материалов быть не должно", db.materialDao().getById(1L))
        } finally {
            db.close()
        }
    }

    /**
     * Создаёт старую базу, добавляет материал и два повторения, возвращает id материала.
     */
    private fun populateOldDatabase(): Long {
        val helper = OldSchemaHelper(context, dbName)
        val db = helper.writableDatabase
        db.execSQL(
            "INSERT INTO material (id, intervals_id, title, content, created_at, is_completed) " +
                "VALUES (1, 1, 'Материал 1', 'Текст', 1000, 0)",
        )
        db.execSQL(
            "INSERT INTO repetition (material_id, number, timestamp, valuation) " +
                "VALUES (1, 1, 2000, -1)",
        )
        db.execSQL(
            "INSERT INTO repetition (material_id, number, timestamp, valuation) " +
                "VALUES (1, 2, 3000, 8)",
        )
        helper.close()
        return 1L
    }

    /** Открывает файл базы напрямую, минуя Room. */
    private fun openRawDatabase(): SQLiteDatabase = SQLiteDatabase.openDatabase(
        context.getDatabasePath(dbName).absolutePath,
        null,
        SQLiteDatabase.OPEN_READONLY,
    )

    /** Есть ли в базе триггеры (старые after_interval_*). */
    private fun hasTriggers(): Boolean = openRawDatabase().use { raw ->
        val cursor = raw.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'trigger'",
            null,
        )
        val has = cursor.moveToFirst()
        cursor.close()
        has
    }

    /** Значение `PRAGMA user_version` — версия схемы в файле базы. */
    private fun readUserVersion(): Int = openRawDatabase().use { raw ->
        val cursor = raw.rawQuery("PRAGMA user_version", null)
        val version = if (cursor.moveToFirst()) cursor.getInt(0) else -1
        cursor.close()
        version
    }
}

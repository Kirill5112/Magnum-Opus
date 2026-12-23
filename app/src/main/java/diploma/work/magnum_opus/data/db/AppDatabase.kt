package diploma.work.magnum_opus.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import diploma.work.magnum_opus.data.db.dao.IntervalsDao
import diploma.work.magnum_opus.data.db.dao.MaterialDao
import diploma.work.magnum_opus.data.db.dao.RepetitionDao
import diploma.work.magnum_opus.data.db.entity.IntervalEntity
import diploma.work.magnum_opus.data.db.entity.IntervalsEntity
import diploma.work.magnum_opus.data.db.entity.MaterialEntity
import diploma.work.magnum_opus.data.db.entity.RepetitionEntity

/**
 * База данных приложения.
 *
 * Схема описана сущностями в [diploma.work.magnum_opus.data.db.entity], доступ к данным —
 * через DAO. Все запросы выполняются на потоках Room, поэтому репозитории больше
 * не оборачивают их в `Dispatchers.IO`.
 */
@Database(
    entities = [
        MaterialEntity::class,
        IntervalsEntity::class,
        IntervalEntity::class,
        RepetitionEntity::class
    ],
    version = AppDatabase.VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun materialDao(): MaterialDao

    abstract fun intervalsDao(): IntervalsDao

    abstract fun repetitionDao(): RepetitionDao

    companion object {
        /**
         * Версия схемы. 7 — последняя версия схемы `SQLiteOpenHelper`,
         * 8 — первая схема Room (переход выполнен [MIGRATION_7_8]).
         */
        const val VERSION = 8

        /** Имя файла базы данных; совпадает с именем из схемы `SQLiteOpenHelper`. */
        const val NAME = "storage"

        /**
         * Наполняет базу набором «Базовый» при первом создании.
         * Вызывается до включения внешних ключей и до миграций существующих данных.
         *
         * Доступен из тестов, чтобы проверять наполнение новой базы.
         */
        internal val seedCallback = object : RoomDatabase.Callback() {
            override fun onCreate(connection: SQLiteConnection) {
                connection.execSQL(
                    "INSERT INTO `intervals` (`id`, `title`, `desc`) VALUES (1, 'Базовый', NULL)"
                )
                connection.execSQL(
                    "INSERT INTO `interval` (`id`, `number`, `delay`) VALUES " +
                        "(1, 1, 1), (1, 2, 20), (1, 3, 480), (1, 4, 1440)"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        /**
         * Возвращает общий экземпляр [AppDatabase] для процесса приложения.
         * Использует application context, поэтому безопасен для хранения в репозиториях.
         */
        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    NAME
                )
                    .addMigrations(MIGRATION_7_8)
                    .addCallback(seedCallback)
                    .build()
                    .also { instance = it }
            }
    }
}
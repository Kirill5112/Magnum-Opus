package diploma.work.magnum_opus.data.db

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Переход с версии 7 (схема `SQLiteOpenHelper`) на версию 8 (первая схема Room).
 *
 * Что меняется:
 * - удаляются триггеры `after_interval_insert` / `after_interval_delete`: количество
 *   задержек больше не хранится в колонке `intervals.quantity`, а считается запросом `COUNT(*)`;
 * - таблицы пересоздаются с явными `NOT NULL`: Room объявляет не-nullable колонки
 *   такими и сверяет это при проверке схемы;
 * - данные переносятся полностью, ничего не удаляется.
 *
 * Внешние ключи во время миграции выключены (Room включает `PRAGMA foreign_keys`
 * только после миграций), поэтому таблицы можно пересоздавать в любом порядке
 * и без каскадного удаления зависимых строк.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {

    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("DROP TRIGGER IF EXISTS after_interval_insert")
        connection.execSQL("DROP TRIGGER IF EXISTS after_interval_delete")

        migrateIntervals(connection)
        migrateMaterial(connection)
        migrateInterval(connection)
        migrateRepetition(connection)
    }

    /** Таблица наборов интервалов: убирается колонка `quantity`. */
    private fun migrateIntervals(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE `intervals_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `desc` TEXT
            )
            """.trimIndent(),
        )
        connection.execSQL(
            "INSERT INTO `intervals_new` (`id`, `title`, `desc`) " +
                "SELECT `id`, `title`, `desc` FROM `intervals`",
        )
        connection.execSQL("DROP TABLE `intervals`")
        connection.execSQL("ALTER TABLE `intervals_new` RENAME TO `intervals`")
    }

    /** Таблица материалов: колонки становятся `NOT NULL`. */
    private fun migrateMaterial(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE `material_new` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `intervals_id` INTEGER NOT NULL,
                `title` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `created_at` INTEGER NOT NULL,
                `is_completed` INTEGER NOT NULL,
                FOREIGN KEY(`intervals_id`) REFERENCES `intervals`(`id`)
                    ON UPDATE NO ACTION ON DELETE NO ACTION
            )
            """.trimIndent(),
        )
        connection.execSQL(
            "INSERT INTO `material_new` (`id`, `intervals_id`, `title`, `content`, `created_at`, `is_completed`) " +
                "SELECT `id`, `intervals_id`, `title`, `content`, `created_at`, `is_completed` FROM `material`",
        )
        connection.execSQL("DROP TABLE `material`")
        connection.execSQL("ALTER TABLE `material_new` RENAME TO `material`")
        // Индекс по внешнему ключу: Room требует его для таблицы material.
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_material_intervals_id` ON `material` (`intervals_id`)",
        )
    }

    /** Таблица задержек: `id` становится `NOT NULL`. */
    private fun migrateInterval(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE `interval_new` (
                `id` INTEGER NOT NULL,
                `number` INTEGER NOT NULL,
                `delay` INTEGER NOT NULL,
                PRIMARY KEY(`id`, `number`),
                FOREIGN KEY(`id`) REFERENCES `intervals`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        connection.execSQL(
            "INSERT INTO `interval_new` (`id`, `number`, `delay`) " +
                "SELECT `id`, `number`, `delay` FROM `interval`",
        )
        connection.execSQL("DROP TABLE `interval`")
        connection.execSQL("ALTER TABLE `interval_new` RENAME TO `interval`")
    }

    /** Таблица повторений: колонки становятся `NOT NULL`. */
    private fun migrateRepetition(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE `repetition_new` (
                `material_id` INTEGER NOT NULL,
                `number` INTEGER NOT NULL,
                `timestamp` INTEGER NOT NULL,
                `valuation` INTEGER NOT NULL,
                PRIMARY KEY(`material_id`, `number`),
                FOREIGN KEY(`material_id`) REFERENCES `material`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        connection.execSQL(
            "INSERT INTO `repetition_new` (`material_id`, `number`, `timestamp`, `valuation`) " +
                "SELECT `material_id`, `number`, `timestamp`, `valuation` FROM `repetition`",
        )
        connection.execSQL("DROP TABLE `repetition`")
        connection.execSQL("ALTER TABLE `repetition_new` RENAME TO `repetition`")
    }
}

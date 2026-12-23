package diploma.work.magnum_opus.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Тестовое воспроизведение схемы версии 7 из удалённого `DatabaseHelper`.
 *
 * Используется только для того, чтобы создать файл базы со старой схемой
 * (с колонкой `quantity` и триггерами) и проверить над ней [MIGRATION_7_8].
 *
 * @param dbName имя файла базы — должно совпадать с тем, который открывает Room,
 * иначе миграция применится не к тем данным.
 */
class OldSchemaHelper(context: Context, dbName: String) : SQLiteOpenHelper(context, dbName, null, 7) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE intervals (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                "desc" TEXT,
                quantity INTEGER DEFAULT 0 CHECK(quantity >= 0)
            )
            """.trimIndent(),
        )
        db.execSQL("INSERT INTO intervals (title) VALUES ('Базовый');")
        db.execSQL(
            """
            CREATE TABLE interval (
                id INTEGER,
                number INTEGER NOT NULL CHECK(number > 0),
                delay INTEGER NOT NULL,
                FOREIGN KEY(id) REFERENCES intervals ON DELETE CASCADE,
                PRIMARY KEY (number, id)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE material (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                intervals_id INTEGER,
                title TEXT,
                content TEXT,
                created_at INTEGER,
                is_completed INTEGER DEFAULT 0 CHECK (is_completed IN (0, 1)),
                FOREIGN KEY(intervals_id) REFERENCES intervals(id)
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE repetition (
                material_id INTEGER,
                number INTEGER,
                timestamp INTEGER,
                valuation INTEGER,
                PRIMARY KEY (number, material_id),
                FOREIGN KEY(material_id) REFERENCES material(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TRIGGER after_interval_insert
            AFTER INSERT ON interval
            FOR EACH ROW
            BEGIN
                UPDATE intervals SET quantity = quantity + 1 WHERE id = NEW.id;
            END;
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TRIGGER after_interval_delete
            AFTER DELETE ON interval
            FOR EACH ROW
            BEGIN
                UPDATE intervals SET quantity = quantity - 1 WHERE id = OLD.id;
            END;
            """.trimIndent(),
        )
        db.execSQL("INSERT INTO interval VALUES (1, 1, 1);")
        db.execSQL("INSERT INTO interval VALUES (1, 2, 20);")
        db.execSQL("INSERT INTO interval VALUES (1, 3, 480);")
        db.execSQL("INSERT INTO interval VALUES (1, 4, 1440);")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
}

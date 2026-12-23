package diploma.work.magnum_opus.data.preferences

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Минимальный набор операций над хранилищем настроек.
 *
 * Позволяет подменить [SharedPreferences] в юнит-тестах на хранилище в памяти
 * без запуска Android-окружения.
 */
internal interface PreferencesStorage {
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun getInt(key: String, defaultValue: Int): Int
    fun putBoolean(key: String, value: Boolean)
    fun putInt(key: String, value: Int)
}

/** Реализация [PreferencesStorage] поверх [SharedPreferences]. */
internal class SharedPreferencesStorage(private val prefs: SharedPreferences) : PreferencesStorage {

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)

    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit { putBoolean(key, value) }
    }

    override fun putInt(key: String, value: Int) {
        prefs.edit { putInt(key, value) }
    }
}

package diploma.work.magnum_opus.data.preferences

import android.content.Context
import androidx.core.content.edit
import diploma.work.magnum_opus.model.MaterialSort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Хранилище пользовательских настроек (фильтр и сортировка списка материалов).
 * Предоставляет типизированный API и [StateFlow] для наблюдения за изменениями.
 */
class PreferencesRepository private constructor(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _completedIsHide = MutableStateFlow(prefs.getBoolean(KEY_COMPLETED_IS_HIDE, false))
    val completedIsHide: StateFlow<Boolean> = _completedIsHide.asStateFlow()

    private val _sortId = MutableStateFlow(prefs.getInt(KEY_SORT_ID, MaterialSort.ID_SORT_DATE))
    val sortId: StateFlow<Int> = _sortId.asStateFlow()

    private val _sortIsIncreasing = MutableStateFlow(prefs.getBoolean(KEY_SORT_DIRECTION, true))
    val sortIsIncreasing: StateFlow<Boolean> = _sortIsIncreasing.asStateFlow()

    fun setCompletedIsHide(value: Boolean) {
        if (_completedIsHide.value == value) return
        prefs.edit { putBoolean(KEY_COMPLETED_IS_HIDE, value) }
        _completedIsHide.value = value
    }

    fun setSortId(value: Int) {
        if (_sortId.value == value) return
        prefs.edit { putInt(KEY_SORT_ID, value) }
        _sortId.value = value
    }

    fun setSortIsIncreasing(value: Boolean) {
        if (_sortIsIncreasing.value == value) return
        prefs.edit { putBoolean(KEY_SORT_DIRECTION, value) }
        _sortIsIncreasing.value = value
    }

    companion object {
        private const val PREFS_NAME = "root_preferences"
        private const val KEY_COMPLETED_IS_HIDE = "completed_is_hide"
        private const val KEY_SORT_ID = "sort_id"
        private const val KEY_SORT_DIRECTION = "sort_direction"

        @Volatile
        private var instance: PreferencesRepository? = null

        fun getInstance(context: Context): PreferencesRepository =
            instance ?: synchronized(this) {
                instance ?: PreferencesRepository(context).also { instance = it }
            }
    }
}

package diploma.work.magnum_opus.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Набор интервалов повторения.
 *
 * Количество задержек не хранится в таблице: оно вычисляется запросом `COUNT(*)`
 * по таблице задержек (см. [IntervalEntity]), поэтому триггеры, поддерживавшие
 * колонку `quantity`, больше не нужны.
 */
@Entity(tableName = "intervals")
data class IntervalsEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "desc")
    val desc: String?,
)

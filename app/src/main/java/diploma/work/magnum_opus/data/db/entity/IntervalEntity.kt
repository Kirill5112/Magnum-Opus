package diploma.work.magnum_opus.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey

/**
 * Задержка повторения в минутах.
 *
 * Пара `(id, number)` уникальна: у одного набора интервалов не может быть
 * двух задержек с одинаковым номером. При удалении набора задержки удаляются
 * каскадно.
 */
@Entity(
    tableName = "interval",
    primaryKeys = ["id", "number"],
    foreignKeys = [
        ForeignKey(
            entity = IntervalsEntity::class,
            parentColumns = ["id"],
            childColumns = ["id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class IntervalEntity(
    val id: Long,
    val number: Int,
    val delay: Long
)
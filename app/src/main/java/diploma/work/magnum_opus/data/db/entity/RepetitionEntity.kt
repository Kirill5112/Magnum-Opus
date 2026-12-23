package diploma.work.magnum_opus.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey

/**
 * Повторение материала.
 *
 * Пара `(material_id, number)` уникальна. [valuation] равна `-1`, пока повторение
 * ещё не оценено. При удалении материала повторения удаляются каскадно.
 */
@Entity(
    tableName = "repetition",
    primaryKeys = ["material_id", "number"],
    foreignKeys = [
        ForeignKey(
            entity = MaterialEntity::class,
            parentColumns = ["id"],
            childColumns = ["material_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RepetitionEntity(
    @ColumnInfo(name = "material_id")
    val materialId: Long,
    val number: Int,
    val timestamp: Long,
    val valuation: Int,
)

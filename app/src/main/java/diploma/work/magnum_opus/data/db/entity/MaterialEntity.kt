package diploma.work.magnum_opus.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Учебный материал.
 *
 * [intervalsId] ссылается на набор интервалов повторения; набор нельзя удалить,
 * пока на него ссылается хотя бы один материал (проверка в репозитории).
 */
@Entity(
    tableName = "material",
    indices = [Index(value = ["intervals_id"])],
    foreignKeys = [
        ForeignKey(
            entity = IntervalsEntity::class,
            parentColumns = ["id"],
            childColumns = ["intervals_id"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
)
data class MaterialEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "intervals_id")
    val intervalsId: Long,
    val title: String,
    val content: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "is_completed")
    val isCompleted: Boolean,
)

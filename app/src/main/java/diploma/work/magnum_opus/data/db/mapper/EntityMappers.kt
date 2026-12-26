package diploma.work.magnum_opus.data.db.mapper

import diploma.work.magnum_opus.data.db.entity.MaterialEntity
import diploma.work.magnum_opus.data.db.entity.RepetitionEntity
import diploma.work.magnum_opus.domain.model.Repetition
import diploma.work.magnum_opus.domain.model.StudyMaterial

/** Сущность материала из БД в доменную модель. */
fun MaterialEntity.toModel(): StudyMaterial = StudyMaterial(
    id = id,
    intervalsId = intervalsId,
    title = title,
    content = content,
    createdAt = createdAt,
    isCompleted = isCompleted,
)

/**
 * Доменная модель материала в сущность БД.
 *
 * Для нового материала [StudyMaterial.id] равен `null`, поэтому в БД уходит `0` —
 * такой id означает «сгенерировать новый».
 */
fun StudyMaterial.toEntity(): MaterialEntity = MaterialEntity(
    id = id ?: 0L,
    intervalsId = intervalsId,
    title = title,
    content = content,
    createdAt = createdAt,
    isCompleted = isCompleted,
)

/** Сущность повторения из БД в доменную модель. */
fun RepetitionEntity.toModel(): Repetition = Repetition(
    materialId = materialId,
    number = number,
    timestamp = timestamp,
    valuation = valuation,
)

/** Доменная модель повторения в сущность БД. */
fun Repetition.toEntity(): RepetitionEntity = RepetitionEntity(
    materialId = materialId,
    number = number,
    timestamp = timestamp,
    valuation = valuation,
)

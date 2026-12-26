package diploma.work.magnum_opus.domain.model

/**
 * Результат оценки свободного ответа пользователя ИИ-сервером (FRIDA-Decisions).
 *
 * Corresponds to the server's `EvaluateResponse` (see `server/app/schemas.py`).
 */
data class AiEvaluation(
    /** Оценка по шкале 0..maxScore (округлённая). */
    val score: Int,
    /** Ожидаемый уровень по распределению модели (до округления). */
    val rawScore: Double,
    /** Уверенность модели (0..1) или null, если оценщик её не вернул. */
    val confidence: Double?,
    /** Фактически использованный оценщик: `frida` или `heuristic`. */
    val evaluator: String,
    /** Идентификатор модели или baseline. */
    val model: String,
    /** Был ли текст обрезан под ограничения контекста модели. */
    val truncated: Boolean,
)

/**
 * Состояние ИИ-сервера (ответ эндпоинта `/health`).
 */
data class AiServerInfo(val status: String, val evaluator: String, val model: String, val version: String, val fallbackReason: String?)

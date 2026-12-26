package diploma.work.magnum_opus.data.ai

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Retrofit-клиент ИИ-сервера оценки (FastAPI, каталог `server/`).
 *
 * Имена полей соответствуют snake_case-схеме сервера: Gson настраивается
 * политикой [com.google.gson.FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES],
 * поэтому в DTO используются camelCase-имена.
 */
interface AiEvaluationApi {

    /** Состояние сервера: какой оценщик и модель активны. */
    @GET("health")
    suspend fun health(): HealthResponseDto

    /** Оценка свободного ответа пользователя по шкале 0..maxScore. */
    @POST("api/v1/evaluate")
    suspend fun evaluate(@Body request: EvaluateRequestDto): EvaluateResponseDto
}

/** Запрос оценки ответа (аналог `EvaluateRequest` на сервере). */
data class EvaluateRequestDto(
    val materialTitle: String,
    val materialContent: String,
    val userAnswer: String,
    val maxScore: Int,
    val includeProbabilities: Boolean = false,
)

/**
 * Ответ оценки (аналог `EvaluateResponse`). Поля `probabilities` и `latencyMs`
 * клиенту не нужны, поэтому опущены — Gson игнорирует неизвестные поля.
 */
data class EvaluateResponseDto(
    val score: Int,
    val rawScore: Double,
    val confidence: Double? = null,
    val model: String,
    val evaluator: String,
    val truncated: Boolean = false,
)

/** Состояние сервера (аналог `HealthResponse`). */
data class HealthResponseDto(
    val status: String,
    val evaluator: String,
    val model: String,
    val version: String,
    val fallbackReason: String? = null,
)

package diploma.work.magnum_opus.data.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Хранилище адреса ИИ-сервера в памяти для юнит-тестов.
 */
private class FakeAiServerStorage(initial: String? = null) : AiServerStorage {
    var stored: String? = initial
        private set

    override fun getUrl(defaultValue: String): String = stored ?: defaultValue

    override fun putUrl(value: String) {
        stored = value
    }
}

/**
 * Фейковый [AiEvaluationApi]: отдаёт заранее заданные ответы или бросает ошибку.
 */
private class FakeAiEvaluationApi(
    var evaluateResponse: EvaluateResponseDto? = null,
    var evaluateError: Throwable? = null,
    var healthResponse: HealthResponseDto? = null,
    var healthError: Throwable? = null,
) : AiEvaluationApi {
    var lastRequest: EvaluateRequestDto? = null
        private set
    var evaluateCalls = 0
        private set

    override suspend fun health(): HealthResponseDto {
        healthError?.let { throw it }
        return healthResponse ?: error("healthResponse не задан")
    }

    override suspend fun evaluate(request: EvaluateRequestDto): EvaluateResponseDto {
        evaluateCalls++
        lastRequest = request
        evaluateError?.let { throw it }
        return evaluateResponse ?: error("evaluateResponse не задан")
    }
}

private fun sampleResponse(): EvaluateResponseDto = EvaluateResponseDto(
    score = 7,
    rawScore = 6.8,
    confidence = 0.42,
    model = "ai-forever/FRIDA-Decisions",
    evaluator = "frida",
    truncated = true,
)

class AiEvaluationRepositoryTest {

    @Test
    fun evaluateMapsResponseToDomain() = runBlocking {
        val api = FakeAiEvaluationApi(evaluateResponse = sampleResponse())
        val repository = AiEvaluationRepository(FakeAiServerStorage(), { api })

        val evaluation = repository.evaluate(
            materialTitle = "TCP",
            materialContent = "Протокол транспортного уровня",
            userAnswer = "Надёжная доставка",
            maxScore = 10,
        ).getOrThrow()

        assertEquals(7, evaluation.score)
        assertEquals(6.8, evaluation.rawScore, 1e-9)
        assertEquals(0.42, evaluation.confidence!!, 1e-9)
        assertEquals("frida", evaluation.evaluator)
        assertEquals("ai-forever/FRIDA-Decisions", evaluation.model)
        assertTrue(evaluation.truncated)
    }

    @Test
    fun evaluateSendsExpectedRequest() = runBlocking {
        val api = FakeAiEvaluationApi(evaluateResponse = sampleResponse())
        val repository = AiEvaluationRepository(FakeAiServerStorage(), { api })

        repository.evaluate(
            materialTitle = "TCP",
            materialContent = "Протокол",
            userAnswer = "Ответ",
            maxScore = 10,
        ).getOrThrow()

        val request = api.lastRequest!!
        assertEquals("TCP", request.materialTitle)
        assertEquals("Протокол", request.materialContent)
        assertEquals("Ответ", request.userAnswer)
        assertEquals(10, request.maxScore)
        assertFalse(request.includeProbabilities)
    }

    @Test
    fun evaluateReturnsFailureWhenApiThrows() = runBlocking {
        val api = FakeAiEvaluationApi(evaluateError = IOException("сервер недоступен"))
        val repository = AiEvaluationRepository(FakeAiServerStorage(), { api })

        val result = repository.evaluate("TCP", "Протокол", "Ответ")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun healthMapsResponseToDomain() = runBlocking {
        val api = FakeAiEvaluationApi(
            healthResponse = HealthResponseDto(
                status = "ok",
                evaluator = "heuristic",
                model = "heuristic-tfidf",
                version = "1.0.0",
                fallbackReason = "FRIDA не загружена",
            ),
        )
        val repository = AiEvaluationRepository(FakeAiServerStorage(), { api })

        val info = repository.health().getOrThrow()

        assertEquals("ok", info.status)
        assertEquals("heuristic", info.evaluator)
        assertEquals("heuristic-tfidf", info.model)
        assertEquals("1.0.0", info.version)
        assertEquals("FRIDA не загружена", info.fallbackReason)
    }

    @Test
    fun healthReturnsFailureWhenApiThrows() = runBlocking {
        val api = FakeAiEvaluationApi(healthError = IOException("нет соединения"))
        val repository = AiEvaluationRepository(FakeAiServerStorage(), { api })

        assertTrue(repository.health().isFailure)
    }

    @Test
    fun setServerUrlNormalizesAndPersists() {
        val storage = FakeAiServerStorage()
        val repository = AiEvaluationRepository(storage, { FakeAiEvaluationApi() })

        repository.setServerUrl("  http://192.168.1.10:8000  ")

        assertEquals("http://192.168.1.10:8000/", repository.serverUrl.value)
        assertEquals("http://192.168.1.10:8000/", storage.stored)
    }

    @Test
    fun setServerUrlIgnoresBlankValue() {
        val storage = FakeAiServerStorage()
        val repository = AiEvaluationRepository(storage, { FakeAiEvaluationApi() })

        repository.setServerUrl("   ")

        assertEquals(AiEvaluationRepository.DEFAULT_SERVER_URL, repository.serverUrl.value)
        assertNull(storage.stored)
    }

    @Test
    fun storedUrlIsUsedOnStartup() {
        val repository = AiEvaluationRepository(
            FakeAiServerStorage("http://192.168.0.5:9000/"),
            { FakeAiEvaluationApi() },
        )

        assertEquals("http://192.168.0.5:9000/", repository.serverUrl.value)
    }

    @Test
    fun normalizeUrlAddsTrailingSlash() {
        assertEquals("http://10.0.2.2:8000/", AiEvaluationRepository.normalizeUrl("http://10.0.2.2:8000"))
        assertEquals("http://10.0.2.2:8000/", AiEvaluationRepository.normalizeUrl("http://10.0.2.2:8000/"))
        assertEquals("", AiEvaluationRepository.normalizeUrl("   "))
    }

    @Test
    fun apiIsCreatedOncePerUrlAndRecreatedOnChange() = runBlocking {
        val createdFor = mutableListOf<String>()
        val apis = mutableMapOf<String, FakeAiEvaluationApi>()
        val repository = AiEvaluationRepository(FakeAiServerStorage()) { url ->
            createdFor.add(url)
            apis.getOrPut(url) { FakeAiEvaluationApi(evaluateResponse = sampleResponse()) }
        }

        repository.evaluate("T", "C", "A").getOrThrow()
        repository.evaluate("T", "C", "A").getOrThrow()
        assertEquals(listOf("http://10.0.2.2:8000/"), createdFor)

        repository.setServerUrl("http://192.168.1.10:9000")
        repository.evaluate("T", "C", "A").getOrThrow()
        assertEquals(listOf("http://10.0.2.2:8000/", "http://192.168.1.10:9000/"), createdFor)
    }
}

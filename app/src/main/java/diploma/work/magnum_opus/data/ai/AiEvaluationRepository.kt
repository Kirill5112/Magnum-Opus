package diploma.work.magnum_opus.data.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.FieldNamingPolicy
import com.google.gson.GsonBuilder
import diploma.work.magnum_opus.domain.model.AiEvaluation
import diploma.work.magnum_opus.domain.model.AiServerInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Хранилище адреса ИИ-сервера.
 *
 * Отделено от [SharedPreferences], чтобы в юнит-тестах подменять его
 * хранилищем в памяти (по образцу [diploma.work.magnum_opus.data.preferences.PreferencesStorage]).
 */
internal interface AiServerStorage {
    fun getUrl(defaultValue: String): String
    fun putUrl(value: String)
}

/** Реализация [AiServerStorage] поверх [SharedPreferences]. */
internal class SharedPreferencesAiServerStorage(private val prefs: SharedPreferences) : AiServerStorage {

    override fun getUrl(defaultValue: String): String = prefs.getString(KEY_SERVER_URL, defaultValue) ?: defaultValue

    override fun putUrl(value: String) {
        prefs.edit { putString(KEY_SERVER_URL, value) }
    }

    private companion object {
        const val KEY_SERVER_URL = "ai_server_url"
    }
}

/**
 * Репозиторий доступа к ИИ-серверу оценки (FRIDA-Decisions).
 *
 * Хранит настраиваемый [baseUrl] в [AiServerStorage] и лениво создаёт
 * [AiEvaluationApi] под текущий адрес; при смене адреса клиент пересоздаётся.
 * Сетевые операции обёрнуты в [Result], чтобы экран мог показать fallback
 * (ручную оценку) без обработки исключений.
 *
 * Конструктор принимает [AiServerStorage] и фабрику API, поэтому в тестах
 * используются хранилище в памяти и фейковый [AiEvaluationApi].
 */
class AiEvaluationRepository internal constructor(
    private val storage: AiServerStorage,
    private val apiProvider: (String) -> AiEvaluationApi,
) {

    private val _serverUrl = MutableStateFlow(storage.getUrl(DEFAULT_SERVER_URL))

    /** Текущий адрес ИИ-сервера. */
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedApi: AiEvaluationApi? = null

    private fun api(): AiEvaluationApi {
        val url = _serverUrl.value
        cachedApi?.let { if (cachedUrl == url) return it }
        return apiProvider(url).also {
            cachedApi = it
            cachedUrl = url
        }
    }

    /** Сохраняет новый адрес сервера (нормализуя завершающий слэш). */
    fun setServerUrl(url: String) {
        val normalized = normalizeUrl(url)
        if (normalized.isEmpty()) return
        storage.putUrl(normalized)
        _serverUrl.value = normalized
    }

    /**
     * Оценивает свободный ответ пользователя по шкале 0..[maxScore].
     * При сетевой ошибке возвращает [Result.failure].
     */
    suspend fun evaluate(
        materialTitle: String,
        materialContent: String,
        userAnswer: String,
        maxScore: Int = DEFAULT_MAX_SCORE,
    ): Result<AiEvaluation> = runCatching {
        val dto = api().evaluate(
            EvaluateRequestDto(
                materialTitle = materialTitle,
                materialContent = materialContent,
                userAnswer = userAnswer,
                maxScore = maxScore,
                includeProbabilities = false,
            ),
        )
        AiEvaluation(
            score = dto.score,
            rawScore = dto.rawScore,
            confidence = dto.confidence,
            evaluator = dto.evaluator,
            model = dto.model,
            truncated = dto.truncated,
        )
    }

    /** Проверяет доступность сервера и активный оценщик. */
    suspend fun health(): Result<AiServerInfo> = runCatching {
        val dto = api().health()
        AiServerInfo(
            status = dto.status,
            evaluator = dto.evaluator,
            model = dto.model,
            version = dto.version,
            fallbackReason = dto.fallbackReason,
        )
    }

    companion object {
        /** Адрес сервера по умолчанию: эмулятор Android видит хост-машину как 10.0.2.2. */
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8000/"
        const val DEFAULT_MAX_SCORE = 10

        /** Приводит адрес к виду с завершающим слэшем (требование Retrofit baseUrl). */
        fun normalizeUrl(url: String): String {
            val trimmed = url.trim()
            return when {
                trimmed.isEmpty() -> ""
                trimmed.endsWith("/") -> trimmed
                else -> "$trimmed/"
            }
        }

        @Volatile
        private var instance: AiEvaluationRepository? = null

        fun getInstance(context: Context): AiEvaluationRepository = instance ?: synchronized(this) {
            instance ?: AiEvaluationRepository(
                storage = SharedPreferencesAiServerStorage(
                    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                ),
                apiProvider = ::createApi,
            ).also { instance = it }
        }

        private const val PREFS_NAME = "ai_preferences"

        /** Создаёт Retrofit-клиент ИИ-сервера под указанный baseUrl. */
        private fun createApi(baseUrl: String): AiEvaluationApi {
            val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()
            val gson = GsonBuilder()
                .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
                .create()
            return Retrofit.Builder()
                .baseUrl(normalizeUrl(baseUrl))
                .client(client)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(AiEvaluationApi::class.java)
        }
    }
}

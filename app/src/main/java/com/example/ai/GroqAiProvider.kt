package com.example.ai

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class GroqAiProvider(
    private val apiKeyProvider: () -> String = {
        try { BuildConfig.GROQ_API_KEY } catch (_: Exception) { "" }
    },
    private val endpointUrl: String = DEFAULT_ENDPOINT,
    private val modelName: String = DEFAULT_MODEL,
    private val client: OkHttpClient = defaultOkHttpClient
) : AiTextProvider {

    override val providerId: String = "groq"
    override val displayName: String = "Groq Llama 3.3 70B"

    @Volatile
    private var rateLimitBlockedUntilMs: Long = 0L

    override fun isConfigured(): Boolean {
        val key = apiKeyProvider().trim()
        return key.isNotBlank() && key != "MY_GROQ_API_KEY" && !key.startsWith("YOUR_")
    }

    override suspend fun generateChatReply(
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userMessage: String
    ): AiProviderResult<String> = executeCompletion(
        systemPrompt = systemPrompt,
        history = history,
        userPrompt = userMessage,
        temperature = 0.3,
        jsonMode = false
    )

    override suspend fun generateStructuredJson(
        systemPrompt: String,
        userPrompt: String
    ): AiProviderResult<String> = executeCompletion(
        systemPrompt = systemPrompt,
        history = emptyList(),
        userPrompt = userPrompt,
        temperature = 0.2,
        jsonMode = true
    )

    private suspend fun executeCompletion(
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userPrompt: String,
        temperature: Double,
        jsonMode: Boolean
    ): AiProviderResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext AiProviderResult(
                status = AiResultStatus.UNCONFIGURED,
                providerId = providerId,
                providerLabel = displayName,
                errorMessage = "GROQ_API_KEY is not configured in BuildConfig."
            )
        }

        val now = System.currentTimeMillis()
        if (now < rateLimitBlockedUntilMs) {
            val remainingSec = ((rateLimitBlockedUntilMs - now) / 1000L).coerceAtLeast(1L).toInt()
            return@withContext AiProviderResult(
                status = AiResultStatus.RATE_LIMITED,
                providerId = providerId,
                providerLabel = displayName,
                errorMessage = "Groq rate-limit cooldown active. Retry in ${remainingSec}s.",
                retryAfterSeconds = remainingSec
            )
        }

        val messagesArray = JSONArray().apply {
            if (systemPrompt.isNotBlank()) {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
            }
            history.takeLast(6).forEach { turn ->
                put(JSONObject().apply {
                    put("role", if (turn.role == "assistant") "assistant" else "user")
                    put("content", turn.content)
                })
            }
            put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }

        val payload = JSONObject().apply {
            put("model", modelName)
            put("messages", messagesArray)
            put("temperature", temperature)
            put("max_tokens", 1024)
            if (jsonMode) {
                put("response_format", JSONObject().apply { put("type", "json_object") })
            }
        }

        val request = Request.Builder()
            .url(endpointUrl)
            .addHeader("Authorization", "Bearer ${apiKeyProvider().trim()}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (response.code == 429) {
                    val retryAfter = response.header("Retry-After")?.toIntOrNull() ?: 30
                    rateLimitBlockedUntilMs = System.currentTimeMillis() + (retryAfter * 1000L)
                    return@withContext AiProviderResult(
                        status = AiResultStatus.RATE_LIMITED,
                        providerId = providerId,
                        providerLabel = displayName,
                        errorMessage = "Groq rate limit exceeded (HTTP 429).",
                        retryAfterSeconds = retryAfter
                    )
                }

                if (!response.isSuccessful) {
                    return@withContext AiProviderResult(
                        status = AiResultStatus.HTTP_ERROR,
                        providerId = providerId,
                        providerLabel = displayName,
                        errorMessage = "Groq HTTP ${response.code}"
                    )
                }

                val root = JSONObject(bodyString)
                val choices = root.optJSONArray("choices")
                val content = choices?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()

                if (content.isBlank()) {
                    return@withContext AiProviderResult(
                        status = AiResultStatus.INVALID_RESPONSE,
                        providerId = providerId,
                        providerLabel = displayName,
                        errorMessage = "Empty completion received from Groq."
                    )
                }

                AiProviderResult(
                    status = AiResultStatus.SUCCESS,
                    data = content,
                    providerId = providerId,
                    providerLabel = displayName
                )
            }
        } catch (io: IOException) {
            AiProviderResult(
                status = AiResultStatus.NETWORK_ERROR,
                providerId = providerId,
                providerLabel = displayName,
                errorMessage = "Network error communicating with Groq: ${io.message}"
            )
        } catch (ex: Exception) {
            AiProviderResult(
                status = AiResultStatus.INVALID_RESPONSE,
                providerId = providerId,
                providerLabel = displayName,
                errorMessage = "Invalid Groq response: ${ex.message}"
            )
        }
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
        const val DEFAULT_MODEL = "llama-3.3-70b-versatile"

        private val defaultOkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}

class GeminiAiProvider(
    private val apiKeyProvider: () -> String = {
        try { BuildConfig.GEMINI_API_KEY } catch (_: Exception) { "" }
    },
    private val modelName: String = "gemini-2.5-flash",
    private val client: OkHttpClient = defaultOkHttpClient
) : AiTextProvider {

    override val providerId: String = "gemini"
    override val displayName: String = "Gemini 2.5 Flash"

    override fun isConfigured(): Boolean {
        val key = apiKeyProvider().trim()
        return key.isNotBlank() && key != "MY_GEMINI_API_KEY" && !key.startsWith("YOUR_")
    }

    override suspend fun generateChatReply(
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userMessage: String
    ): AiProviderResult<String> = executeGemini(
        prompt = buildString {
            appendLine(systemPrompt)
            if (history.isNotEmpty()) {
                appendLine()
                appendLine("--- RECENT CONVERSATION ---")
                history.takeLast(4).forEach {
                    appendLine("${it.role.uppercase()}: ${it.content}")
                }
            }
            appendLine()
            appendLine("--- USER MESSAGE ---")
            appendLine(userMessage)
        },
        jsonMode = false
    )

    override suspend fun generateStructuredJson(
        systemPrompt: String,
        userPrompt: String
    ): AiProviderResult<String> = executeGemini(
        prompt = "$systemPrompt\n\n$userPrompt",
        jsonMode = true
    )

    private suspend fun executeGemini(
        prompt: String,
        jsonMode: Boolean
    ): AiProviderResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext AiProviderResult(
                status = AiResultStatus.UNCONFIGURED,
                providerId = providerId,
                providerLabel = displayName,
                errorMessage = "GEMINI_API_KEY is not configured."
            )
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=${apiKeyProvider().trim()}"
        val jsonBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
            if (jsonMode) {
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.2)
                })
            }
        }

        val request = Request.Builder()
            .url(url)
            .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 429) {
                    return@withContext AiProviderResult(
                        status = AiResultStatus.RATE_LIMITED,
                        providerId = providerId,
                        providerLabel = displayName,
                        errorMessage = "Gemini rate limit exceeded (HTTP 429)."
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext AiProviderResult(
                        status = AiResultStatus.HTTP_ERROR,
                        providerId = providerId,
                        providerLabel = displayName,
                        errorMessage = "Gemini HTTP ${response.code}"
                    )
                }

                val root = JSONObject(bodyStr)
                val text = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                    .orEmpty()

                if (text.isBlank()) {
                    return@withContext AiProviderResult(
                        status = AiResultStatus.INVALID_RESPONSE,
                        providerId = providerId,
                        providerLabel = displayName,
                        errorMessage = "Empty Gemini response."
                    )
                }
                AiProviderResult(
                    status = AiResultStatus.SUCCESS,
                    data = text,
                    providerId = providerId,
                    providerLabel = displayName
                )
            }
        } catch (io: IOException) {
            AiProviderResult(
                status = AiResultStatus.NETWORK_ERROR,
                providerId = providerId,
                providerLabel = displayName,
                errorMessage = "Network error: ${io.message}"
            )
        } catch (ex: Exception) {
            AiProviderResult(
                status = AiResultStatus.INVALID_RESPONSE,
                providerId = providerId,
                providerLabel = displayName,
                errorMessage = "Malformed Gemini response: ${ex.message}"
            )
        }
    }

    companion object {
        private val defaultOkHttpClient = OkHttpClient.Builder()
            .connectTimeout(45, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }
}

data class AiOrchestrationOutcome(
    val text: String?,
    val providerUsed: String,
    val fallbackUsed: Boolean,
    val statusNote: String? = null
)

class AiCoordinator(
    private val groqProvider: AiTextProvider = GroqAiProvider(),
    private val geminiProvider: AiTextProvider = GeminiAiProvider()
) {
    fun availableProviderOptions(): List<Pair<String, String>> = listOf(
        "groq" to "Groq (Llama 3.3 70B)",
        "gemini" to "Gemini Flash",
        "offline" to "SUKAM Offline Engine"
    )

    suspend fun requestChat(
        preferredProviderId: String,
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userMessage: String
    ): AiOrchestrationOutcome {
        if (preferredProviderId == "offline") {
            return AiOrchestrationOutcome(
                text = null,
                providerUsed = "SUKAM Offline Clinical Engine",
                fallbackUsed = false,
                statusNote = "Offline Clinical Mode active"
            )
        }

        val orderedProviders = when (preferredProviderId) {
            "gemini" -> listOf(geminiProvider, groqProvider)
            else -> listOf(groqProvider, geminiProvider)
        }

        val failureReasons = mutableListOf<String>()
        for ((index, provider) in orderedProviders.withIndex()) {
            val res = provider.generateChatReply(systemPrompt, history, userMessage)
            if (res.status == AiResultStatus.SUCCESS && !res.data.isNullOrBlank()) {
                return AiOrchestrationOutcome(
                    text = res.data,
                    providerUsed = provider.displayName,
                    fallbackUsed = index > 0,
                    statusNote = if (index > 0 && failureReasons.isNotEmpty()) {
                        "Switched from ${failureReasons.first()} to ${provider.displayName}"
                    } else null
                )
            }
            failureReasons.add("${provider.displayName}: ${res.errorMessage ?: res.status.name}")
        }

        return AiOrchestrationOutcome(
            text = null,
            providerUsed = "SUKAM Offline Clinical Engine",
            fallbackUsed = true,
            statusNote = failureReasons.firstOrNull() ?: "Cloud AI unavailable; using offline clinical engine"
        )
    }

    suspend fun requestStructuredJson(
        preferredProviderId: String,
        systemPrompt: String,
        userPrompt: String
    ): AiOrchestrationOutcome {
        if (preferredProviderId == "offline") {
            return AiOrchestrationOutcome(
                text = null,
                providerUsed = "SUKAM Offline Clinical Engine",
                fallbackUsed = false,
                statusNote = "Offline Clinical Mode active"
            )
        }

        val orderedProviders = when (preferredProviderId) {
            "gemini" -> listOf(geminiProvider, groqProvider)
            else -> listOf(groqProvider, geminiProvider)
        }

        val failureReasons = mutableListOf<String>()
        for ((index, provider) in orderedProviders.withIndex()) {
            val res = provider.generateStructuredJson(systemPrompt, userPrompt)
            if (res.status == AiResultStatus.SUCCESS && !res.data.isNullOrBlank()) {
                return AiOrchestrationOutcome(
                    text = res.data,
                    providerUsed = provider.displayName,
                    fallbackUsed = index > 0,
                    statusNote = if (index > 0 && failureReasons.isNotEmpty()) {
                        "Switched to ${provider.displayName}"
                    } else null
                )
            }
            failureReasons.add("${provider.displayName}: ${res.errorMessage ?: res.status.name}")
        }

        return AiOrchestrationOutcome(
            text = null,
            providerUsed = "SUKAM Offline Clinical Engine",
            fallbackUsed = true,
            statusNote = failureReasons.firstOrNull()
        )
    }
}

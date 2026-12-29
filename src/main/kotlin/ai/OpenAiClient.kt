package com.example.ai

import com.example.model.AiResponse
import com.example.service.AiGenerationException
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.serialization.ContentConvertException
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

/** Talks to any OpenAI-compatible /chat/completions endpoint (OpenAI, Groq, Gemini compat, etc.). */
class OpenAiClient(
    private val apiKey: String,
    private val model: String,
    private val baseUrl: String,
    private val budget: TokenBudget? = null,
    private val maxAttempts: Int = 3,
    private val backoffMillis: Long = 1_000,
    private val http: HttpClient = defaultHttpClient()
) : AiClient, AutoCloseable {

    private val log = LoggerFactory.getLogger(OpenAiClient::class.java)

    override val name = "openai:$model"

    override suspend fun generate(prompt: String): AiResponse {
        budget?.checkAvailable()
        val response = send(prompt)
        val body = try {
            response.body<ChatResponse>()
        } catch (e: ContentConvertException) {
            throw AiGenerationException("AI provider returned an unreadable response", e)
        } catch (e: SerializationException) {
            throw AiGenerationException("AI provider returned an unreadable response", e)
        }
        body.usage?.let {
            log.info("AI usage: prompt={} completion={} total={}", it.promptTokens, it.completionTokens, it.totalTokens)
            budget?.record(it.totalTokens)
        }
        val content = body.choices.firstOrNull()?.message?.content
            ?: throw AiGenerationException("AI provider returned no content")
        return try {
            JSON.decodeFromString<AiResponse>(content)
        } catch (e: SerializationException) {
            throw AiGenerationException("AI response was not valid JSON", e)
        }
    }

    /** Retries 429, 5xx and network errors with exponential backoff (honouring Retry-After); other errors fail immediately. */
    private suspend fun send(prompt: String): HttpResponse {
        var lastError: Exception? = null
        for (attempt in 1..maxAttempts) {
            var waitMillis = backoffMillis * (1L shl (attempt - 1))
            try {
                val response = http.post("${baseUrl.trimEnd('/')}/chat/completions") {
                    bearerAuth(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(
                        ChatRequest(
                            model = model,
                            messages = listOf(ChatMessage("user", prompt)),
                            temperature = 0.2,
                            maxTokens = MAX_OUTPUT_TOKENS,
                            responseFormat = ResponseFormat("json_object")
                        )
                    )
                }
                val status = response.status.value
                if (response.status.isSuccess()) return response
                if (status != 429 && status < 500) {
                    log.error("AI provider returned {}", response.status)
                    throw AiGenerationException("AI provider returned $status")
                }
                lastError = AiGenerationException("AI provider returned $status")
                response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.let {
                    waitMillis = (it * 1000).coerceIn(0, MAX_RETRY_AFTER_MILLIS)
                }
                log.warn("AI provider returned {} (attempt {}/{})", status, attempt, maxAttempts)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                log.warn("AI provider call failed (attempt {}/{}): {}", attempt, maxAttempts, e.message)
            }
            if (attempt < maxAttempts) delay(waitMillis)
        }
        throw AiGenerationException("AI provider unavailable after $maxAttempts attempts", lastError)
    }

    override fun close() = http.close()

    @Serializable
    private data class ChatRequest(
        val model: String,
        val messages: List<ChatMessage>,
        val temperature: Double,
        @SerialName("max_tokens") val maxTokens: Int,
        @SerialName("response_format") val responseFormat: ResponseFormat
    )

    @Serializable
    private data class ChatMessage(val role: String, val content: String)

    @Serializable
    private data class ResponseFormat(val type: String)

    @Serializable
    private data class ChatResponse(val choices: List<Choice> = emptyList(), val usage: Usage? = null)

    @Serializable
    private data class Usage(
        @SerialName("prompt_tokens") val promptTokens: Long = 0,
        @SerialName("completion_tokens") val completionTokens: Long = 0,
        @SerialName("total_tokens") val totalTokens: Long = 0
    )

    @Serializable
    private data class Choice(val message: ChatMessage)

    private companion object {
        const val MAX_OUTPUT_TOKENS = 450
        const val MAX_RETRY_AFTER_MILLIS = 30_000L
        val JSON = Json { ignoreUnknownKeys = true }

        fun defaultHttpClient() = HttpClient(CIO) {
            install(ContentNegotiation) { json(JSON) }
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 5_000
            }
        }
    }
}

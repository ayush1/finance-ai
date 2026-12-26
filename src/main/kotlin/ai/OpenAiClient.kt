package com.example.ai

import com.example.model.AiResponse
import com.example.service.AiGenerationException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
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
    private val http: HttpClient = defaultHttpClient()
) : AiClient, AutoCloseable {

    private val log = LoggerFactory.getLogger(OpenAiClient::class.java)

    override val name = "openai:$model"

    override suspend fun generate(prompt: String): AiResponse {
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
        if (!response.status.isSuccess()) {
            log.error("AI provider returned {}", response.status)
            throw AiGenerationException("AI provider returned ${response.status.value}")
        }
        val content = response.body<ChatResponse>().choices.firstOrNull()?.message?.content
            ?: throw AiGenerationException("AI provider returned no content")
        return try {
            JSON.decodeFromString<AiResponse>(content)
        } catch (e: SerializationException) {
            throw AiGenerationException("AI response was not valid JSON", e)
        }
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
    private data class ChatResponse(val choices: List<Choice> = emptyList())

    @Serializable
    private data class Choice(val message: ChatMessage)

    private companion object {
        const val MAX_OUTPUT_TOKENS = 450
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

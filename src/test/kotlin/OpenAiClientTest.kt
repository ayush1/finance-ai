package com.example

import com.example.ai.OpenAiClient
import com.example.service.AiGenerationException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OpenAiClientTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun client(engine: MockEngine) = OpenAiClient(
        apiKey = "k", model = "m", baseUrl = "https://example.test/v1/",
        http = HttpClient(engine) { install(ContentNegotiation) { json() } }
    )

    @Test
    fun `parses model JSON and sends auth, model and json mode`() = runTest {
        var requestBody = ""
        var auth: String? = null
        val engine = MockEngine { req ->
            requestBody = req.body.toByteArray().decodeToString()
            auth = req.headers[HttpHeaders.Authorization]
            assertEquals("https://example.test/v1/chat/completions", req.url.toString())
            val content = """{"summary":"s","strengths":["a"],"risks":["b"],"thingsToWatch":["c"],"extra":1}"""
                .replace("\"", "\\\"")
            respond("""{"choices":[{"message":{"role":"assistant","content":"$content"}}]}""", HttpStatusCode.OK, jsonHeaders)
        }
        val result = client(engine).generate("hello")
        assertEquals("s", result.summary)
        assertEquals(listOf("c"), result.thingsToWatch)
        assertEquals("Bearer k", auth)
        assertTrue(requestBody.contains("\"json_object\"") && requestBody.contains("\"model\":\"m\""), requestBody)
    }

    @Test
    fun `non-2xx from provider becomes AiGenerationException`() = runTest {
        val engine = MockEngine { respond("{}", HttpStatusCode.TooManyRequests, jsonHeaders) }
        assertFailsWith<AiGenerationException> { client(engine).generate("x") }
    }

    @Test
    fun `non-JSON model output becomes AiGenerationException`() = runTest {
        val engine = MockEngine {
            respond("""{"choices":[{"message":{"role":"assistant","content":"sorry, no"}}]}""", HttpStatusCode.OK, jsonHeaders)
        }
        assertFailsWith<AiGenerationException> { client(engine).generate("x") }
    }
}

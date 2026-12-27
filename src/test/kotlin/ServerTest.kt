package com.example

import com.example.ai.AiClient
import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.model.AiResponse
import com.example.provider.FakeFinancialDataProvider
import com.example.security.SecurityConfig
import com.example.service.AiGenerationException
import com.example.service.CompanyService
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServerTest {

    private class FakeAi(private val result: () -> AiResponse) : AiClient {
        var calls = 0
        override val name = "fake"
        override suspend fun generate(prompt: String): AiResponse {
            calls++
            lastPrompt = prompt
            return result()
        }
        var lastPrompt = ""
    }

    private val goodResponse = AiResponse(
        summary = "Infosys makes steady money and owes very little.",
        strengths = listOf("Low debt"),
        risks = listOf("Slower demand"),
        thingsToWatch = listOf("Client spending")
    )

    private fun ApplicationTestBuilder.app(ai: AiClient) {
        environment { config = MapApplicationConfig() }
        application {
            configureApp(
                CompanyService(FakeFinancialDataProvider(), FinancialAnalyzer(), PromptBuilder(), ai),
                ai,
                SecurityConfig(apiKeys = emptySet())
            )
        }
    }

    @Test
    fun `health endpoint reports ok`() = testApplication {
        app(FakeAi { goodResponse })
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("\"status\":\"ok\""))
    }

    @Test
    fun `known symbol returns explanation and second call is served from cache`() = testApplication {
        val ai = FakeAi { goodResponse }
        app(ai)
        val first = client.get("/api/v1/companies/infy/explanation")
        assertEquals(HttpStatusCode.OK, first.status)
        val body = first.bodyAsText()
        assertTrue(body.contains("\"symbol\":\"INFY\""), body)
        assertTrue(body.contains("Low debt"), body)
        assertTrue(ai.lastPrompt.contains("Infosys Limited"), ai.lastPrompt)

        client.get("/api/v1/companies/INFY/explanation")
        assertEquals(1, ai.calls)
    }

    @Test
    fun `unknown symbol is 404 and never calls the AI`() = testApplication {
        val ai = FakeAi { goodResponse }
        app(ai)
        assertEquals(HttpStatusCode.NotFound, client.get("/api/v1/companies/NOPE/explanation").status)
        assertEquals(0, ai.calls)
    }

    @Test
    fun `malformed symbol is 400`() = testApplication {
        app(FakeAi { goodResponse })
        assertEquals(HttpStatusCode.BadRequest, client.get("/api/v1/companies/a%20b%3B/explanation").status)
    }

    @Test
    fun `invalid AI output is 502`() = testApplication {
        app(FakeAi { AiResponse(summary = "x") })
        assertEquals(HttpStatusCode.BadGateway, client.get("/api/v1/companies/TCS/explanation").status)
    }

    @Test
    fun `AI provider failure is 502`() = testApplication {
        app(FakeAi { throw AiGenerationException("boom") })
        assertEquals(HttpStatusCode.BadGateway, client.get("/api/v1/companies/TCS/explanation").status)
    }
}

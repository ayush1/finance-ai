package com.example

import com.example.ai.AiClient
import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.model.AiResponse
import com.example.provider.FakeFinancialDataProvider
import com.example.security.SecurityConfig
import com.example.service.CompanyService
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.options
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SecurityTest {
    private val key = "test-key-0123456789"
    private val path = "/api/v1/companies/INFY/explanation"

    private val ai = object : AiClient {
        override val name = "fake"
        override suspend fun generate(prompt: String) =
            AiResponse("Simple summary.", listOf("a"), listOf("b"), listOf("c"))
    }

    private fun ApplicationTestBuilder.app(security: SecurityConfig) {
        environment { config = MapApplicationConfig() }
        application {
            configureApp(CompanyService(FakeFinancialDataProvider(), FinancialAnalyzer(), PromptBuilder(), ai), ai, security)
        }
    }

    @Test
    fun `api requires a valid key`() = testApplication {
        app(SecurityConfig(setOf(key)))
        assertEquals(HttpStatusCode.Unauthorized, client.get(path).status)
        assertEquals(HttpStatusCode.Unauthorized, client.get(path) { header("X-API-Key", "wrong") }.status)
        assertEquals(HttpStatusCode.OK, client.get(path) { header("X-API-Key", key) }.status)
    }

    @Test
    fun `any configured key is accepted so keys can be rotated`() = testApplication {
        app(SecurityConfig(setOf(key, "second-key-0123456789")))
        assertEquals(HttpStatusCode.OK, client.get(path) { header("X-API-Key", "second-key-0123456789") }.status)
    }

    @Test
    fun `health stays open for load balancers`() = testApplication {
        app(SecurityConfig(setOf(key)))
        assertEquals(HttpStatusCode.OK, client.get("/health").status)
    }

    @Test
    fun `no configured keys means auth is disabled`() = testApplication {
        app(SecurityConfig(emptySet()))
        assertEquals(HttpStatusCode.OK, client.get(path).status)
    }

    @Test
    fun `rate limit returns 429 per key after the limit`() = testApplication {
        app(SecurityConfig(setOf(key, "other-key-0123456789"), rateLimitPerMinute = 2))
        repeat(2) { assertEquals(HttpStatusCode.OK, client.get(path) { header("X-API-Key", key) }.status) }
        val limited = client.get(path) { header("X-API-Key", key) }
        assertEquals(HttpStatusCode.TooManyRequests, limited.status)
        assertNotNull(limited.headers[HttpHeaders.RetryAfter])
        assertEquals(HttpStatusCode.OK, client.get(path) { header("X-API-Key", "other-key-0123456789") }.status)
    }

    @Test
    fun `security headers are set`() = testApplication {
        app(SecurityConfig(setOf(key)))
        val h = client.get("/health").headers
        assertEquals("nosniff", h["X-Content-Type-Options"])
        assertEquals("DENY", h["X-Frame-Options"])
        assertNotNull(h["Strict-Transport-Security"])
        assertNotNull(h["Content-Security-Policy"])
    }

    @Test
    fun `cors allows only configured origins`() = testApplication {
        app(SecurityConfig(setOf(key), allowedOrigins = listOf("https://app.example.com")))
        suspend fun preflight(origin: String) = client.options(path) {
            header(HttpHeaders.Origin, origin)
            header(HttpHeaders.AccessControlRequestMethod, "GET")
            header(HttpHeaders.AccessControlRequestHeaders, "X-API-Key")
        }
        assertEquals("https://app.example.com", preflight("https://app.example.com").headers[HttpHeaders.AccessControlAllowOrigin])
        assertNull(preflight("https://evil.example.com").headers[HttpHeaders.AccessControlAllowOrigin])
    }

    @Test
    fun `config from env fails fast without keys and validates values`() {
        fun cfg(vararg pairs: Pair<String, String>) = SecurityConfig.fromEnv(mapOf(*pairs)::get)
        assertFailsWith<IllegalStateException> { cfg() }
        assertFailsWith<IllegalStateException> { cfg("API_KEYS" to "short") }
        assertFailsWith<IllegalStateException> { cfg("API_KEYS" to key, "RATE_LIMIT_PER_MINUTE" to "abc") }
        assertFalse(cfg("ALLOW_NO_AUTH" to "true").authEnabled)
        val c = cfg("API_KEYS" to "$key, second-key-0123456789", "CORS_ALLOWED_ORIGINS" to "https://a.com", "RATE_LIMIT_PER_MINUTE" to "5")
        assertEquals(2, c.apiKeys.size)
        assertEquals(5, c.rateLimitPerMinute)
        assertTrue(c.authEnabled)
    }

    private fun assertFalse(b: Boolean) = kotlin.test.assertFalse(b)
}

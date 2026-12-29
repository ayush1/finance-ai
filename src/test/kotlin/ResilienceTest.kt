package com.example

import com.example.ai.AiClient
import com.example.ai.OpenAiClient
import com.example.ai.PromptBuilder
import com.example.ai.TokenBudget
import com.example.analysis.FinancialAnalyzer
import com.example.database.DatabaseFactory
import com.example.model.AiResponse
import com.example.provider.FakeFinancialDataProvider
import com.example.scheduler.CompanyRefreshJob
import com.example.scheduler.LeaderElection
import com.example.scheduler.PostgresLeaderElection
import com.example.service.AiBudgetExceededException
import com.example.service.AiGenerationException
import com.example.service.CompanyService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResilienceTest {
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
    private val okBody = """{"choices":[{"message":{"role":"assistant","content":"{\"summary\":\"s\",\"strengths\":[\"a\"],\"risks\":[\"b\"],\"thingsToWatch\":[\"c\"]}"}}],"usage":{"prompt_tokens":100,"completion_tokens":50,"total_tokens":150}}"""

    private fun client(engine: MockEngine, budget: TokenBudget? = null) = OpenAiClient(
        apiKey = "k", model = "m", baseUrl = "https://example.test/v1",
        budget = budget, maxAttempts = 3, backoffMillis = 1000,
        http = HttpClient(engine) { install(ContentNegotiation) { json() } }
    )

    @Test
    fun `retries 429 and 5xx with exponential backoff then succeeds`() = runTest {
        var calls = 0
        val c = client(MockEngine {
            when (++calls) {
                1 -> respond("", HttpStatusCode.TooManyRequests)
                2 -> respond("", HttpStatusCode.BadGateway)
                else -> respond(okBody, HttpStatusCode.OK, jsonHeaders)
            }
        })
        assertEquals("s", c.generate("x").summary)
        assertEquals(3, calls)
        assertEquals(1000L + 2000L, currentTime)
    }

    @Test
    fun `honours Retry-After`() = runTest {
        var calls = 0
        val c = client(MockEngine {
            if (++calls == 1) respond("", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "7"))
            else respond(okBody, HttpStatusCode.OK, jsonHeaders)
        })
        c.generate("x")
        assertEquals(7000L, currentTime)
    }

    @Test
    fun `gives up after max attempts`() = runTest {
        var calls = 0
        val c = client(MockEngine { calls++; respond("", HttpStatusCode.ServiceUnavailable) })
        assertFailsWith<AiGenerationException> { c.generate("x") }
        assertEquals(3, calls)
    }

    @Test
    fun `retries network errors`() = runTest {
        var calls = 0
        val c = client(MockEngine { if (++calls < 2) throw IOException("reset") else respond(okBody, HttpStatusCode.OK, jsonHeaders) })
        c.generate("x")
        assertEquals(2, calls)
    }

    @Test
    fun `does not retry client errors`() = runTest {
        var calls = 0
        val c = client(MockEngine { calls++; respond("", HttpStatusCode.BadRequest) })
        assertFailsWith<AiGenerationException> { c.generate("x") }
        assertEquals(1, calls)
    }

    @Test
    fun `malformed 200 body is an AiGenerationException not a crash`() = runTest {
        val c = client(MockEngine { respond("not json", HttpStatusCode.OK, jsonHeaders) })
        assertFailsWith<AiGenerationException> { c.generate("x") }
    }

    @Test
    fun `token usage is recorded and the budget blocks further calls without hitting the API`() = runTest {
        var calls = 0
        val budget = TokenBudget(dailyLimit = 200)
        val c = client(MockEngine { calls++; respond(okBody, HttpStatusCode.OK, jsonHeaders) }, budget)
        c.generate("x")
        assertEquals(150, budget.usedToday())
        c.generate("x")
        assertFailsWith<AiBudgetExceededException> { c.generate("x") }
        assertEquals(2, calls)
    }

    @Test
    fun `budget resets on a new UTC day`() {
        var now = 0L
        val budget = TokenBudget(100, clock = { now })
        budget.record(100)
        assertFailsWith<AiBudgetExceededException> { budget.checkAvailable() }
        now = 86_400_000L
        budget.checkAvailable()
        assertEquals(0, budget.usedToday())
    }

    @Test
    fun `concurrent requests for one symbol make a single AI call`() = runTest {
        var calls = 0
        val ai = object : AiClient {
            override val name = "slow"
            override suspend fun generate(prompt: String): AiResponse {
                calls++
                delay(500)
                return AiResponse("s", listOf("a"), listOf("b"), listOf("c"))
            }
        }
        val svc = CompanyService(FakeFinancialDataProvider(), FinancialAnalyzer(), PromptBuilder(), ai)
        val results = coroutineScope { (1..10).map { async { svc.explainCompany("INFY") } }.awaitAll() }
        assertEquals(1, calls)
        assertTrue(results.all { it == results.first() })
    }

    @Test
    fun `different symbols still generate independently`() = runTest {
        var calls = 0
        val ai = object : AiClient {
            override val name = "fake"
            override suspend fun generate(prompt: String): AiResponse {
                calls++
                return AiResponse("s", listOf("a"), listOf("b"), listOf("c"))
            }
        }
        val svc = CompanyService(FakeFinancialDataProvider(), FinancialAnalyzer(), PromptBuilder(), ai)
        svc.explainCompany("INFY")
        svc.explainCompany("TCS")
        assertEquals(2, calls)
    }

    private class Leader(var leader: Boolean) : LeaderElection {
        override suspend fun isLeader() = leader
    }

    @Test
    fun `refresh job skips cycles when it is not the leader`() = runTest {
        var calls = 0
        val ai = object : AiClient {
            override val name = "fake"
            override suspend fun generate(prompt: String): AiResponse {
                calls++
                return AiResponse("s", listOf("a"), listOf("b"), listOf("c"))
            }
        }
        val svc = CompanyService(FakeFinancialDataProvider(), FinancialAnalyzer(), PromptBuilder(), ai)
        val leader = Leader(false)
        val job = async { CompanyRefreshJob(FakeFinancialDataProvider(), svc, 1000, initialDelayMillis = 0, leader = leader).run() }
        delay(2500)
        assertEquals(0, calls)
        leader.leader = true
        repeat(100) { if (calls == 0) { delay(1000); Thread.sleep(20) } }
        assertTrue(calls > 0)
        job.cancel()
    }

    @Test
    fun `refresh cycle stops early when the AI budget is exhausted`() = runTest {
        var calls = 0
        val ai = object : AiClient {
            override val name = "fake"
            override suspend fun generate(prompt: String): AiResponse {
                calls++
                throw AiBudgetExceededException(1)
            }
        }
        val svc = CompanyService(FakeFinancialDataProvider(), FinancialAnalyzer(), PromptBuilder(), ai)
        CompanyRefreshJob(FakeFinancialDataProvider(), svc, 1000).runOnce()
        assertEquals(1, calls)
    }

    // Needs a real Postgres: TEST_DATABASE_URL=postgres://user:pass@localhost:5432/db ./gradlew test
    @Test
    fun `only one connection can hold the postgres leader lock`() = runTest {
        val url = System.getenv("TEST_DATABASE_URL") ?: return@runTest println("SKIPPED: TEST_DATABASE_URL not set")
        val ds1 = DatabaseFactory.connect(url)
        val ds2 = DatabaseFactory.connect(url)
        val a = PostgresLeaderElection(ds1, lockKey = 991_001L)
        val b = PostgresLeaderElection(ds2, lockKey = 991_001L)
        try {
            assertTrue(a.isLeader())
            assertTrue(a.isLeader())
            assertFalse(b.isLeader())
            a.close()
            assertTrue(b.isLeader())
        } finally {
            a.close(); b.close(); ds1.close(); ds2.close()
        }
    }
}

package com.example

import com.example.ai.AiClient
import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.database.DatabaseFactory
import com.example.model.AiResponse
import com.example.model.CompanyExplanation
import com.example.provider.MockFinancialDataProviderImpl
import com.example.service.CompanyService
import com.example.service.ExplanationStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ExplanationStoreTest {

    private class FakeAi : AiClient {
        var calls = 0
        override val name = "fake"
        override suspend fun generate(prompt: String): AiResponse {
            calls++
            return AiResponse("Steady business with little debt.", listOf("Low debt"), listOf("Demand"), listOf("Deals"))
        }
    }

    private class FakeStore : ExplanationStore {
        val rows = mutableMapOf<String, Pair<Long, CompanyExplanation>>()
        var failReads = false
        var failWrites = false
        override suspend fun find(symbol: String, promptVersion: String, model: String, notBefore: Long): CompanyExplanation? {
            if (failReads) error("db down")
            return rows["$symbol|$promptVersion|$model"]?.takeIf { it.first >= notBefore }?.second
        }
        val hashes = mutableMapOf<String, String>()
        var touches = 0
        override suspend fun findDataHash(symbol: String, promptVersion: String, model: String) =
            hashes["$symbol|$promptVersion|$model"]
        override suspend fun touch(symbol: String, promptVersion: String, model: String) { touches++ }
        override suspend fun save(symbol: String, promptVersion: String, model: String, dataHash: String, explanation: CompanyExplanation) {
            if (failWrites) error("db down")
            rows["$symbol|$promptVersion|$model"] = System.currentTimeMillis() to explanation
            hashes["$symbol|$promptVersion|$model"] = dataHash
        }
    }

    private fun service(ai: AiClient, store: ExplanationStore) =
        CompanyService(MockFinancialDataProviderImpl(), FinancialAnalyzer(), PromptBuilder(), ai, store = store)

    @Test
    fun `explanation is persisted and a fresh instance serves it without calling the AI`() = runTest {
        val store = FakeStore()
        val ai1 = FakeAi()
        service(ai1, store).explainCompany("INFY")
        assertEquals(1, ai1.calls)
        assertNotNull(store.rows["INFY|${PromptBuilder.VERSION}|fake"])

        val ai2 = FakeAi()
        val restarted = service(ai2, store)
        assertEquals("INFY", restarted.explainCompany("infy").symbol)
        assertEquals(0, ai2.calls)
    }

    @Test
    fun `a different model does not reuse stored explanations`() = runTest {
        val store = FakeStore()
        service(FakeAi(), store).explainCompany("INFY")
        val other = object : AiClient by FakeAi() {
            var calls = 0
            override val name = "other-model"
            override suspend fun generate(prompt: String): AiResponse { calls++; return FakeAi().generate(prompt) }
        }
        service(other, store).explainCompany("INFY")
        assertEquals(1, other.calls)
    }

    @Test
    fun `store failures degrade to generating instead of failing the request`() = runTest {
        val store = FakeStore().apply { failReads = true; failWrites = true }
        val ai = FakeAi()
        assertEquals("INFY", service(ai, store).explainCompany("INFY").symbol)
        assertEquals(1, ai.calls)
    }

    @Test
    fun `postgres URI is converted to JDBC with decoded credentials`() {
        val s = DatabaseFactory.parseUrl("postgres://app:p%40ss@db.example.com:5432/fin?sslmode=require")
        assertEquals("jdbc:postgresql://db.example.com:5432/fin?sslmode=require", s.jdbcUrl)
        assertEquals("app", s.username)
        assertEquals("p@ss", s.password)
    }

    @Test
    fun `jdbc URL is passed through and bad schemes are rejected`() {
        val s = DatabaseFactory.parseUrl("jdbc:postgresql://h/db?user=a&password=b")
        assertEquals("jdbc:postgresql://h/db?user=a&password=b", s.jdbcUrl)
        assertNull(s.username)
        kotlin.test.assertFailsWith<IllegalArgumentException> { DatabaseFactory.parseUrl("mysql://h/db") }
    }

    @Test
    fun `refresh skips the AI when data is unchanged and regenerates when it changed`() = runTest {
        val store = FakeStore()
        val ai = FakeAi()
        val svc = service(ai, store)
        svc.explainCompany("INFY")
        assertEquals(1, ai.calls)

        assertEquals(CompanyService.RefreshOutcome.UNCHANGED, svc.refreshCompany("INFY"))
        assertEquals(1, ai.calls)
        assertEquals(1, store.touches)

        store.hashes["INFY|${PromptBuilder.VERSION}|fake"] = "old-hash"
        assertEquals(CompanyService.RefreshOutcome.REGENERATED, svc.refreshCompany("INFY"))
        assertEquals(2, ai.calls)
    }

    @Test
    fun `refresh job continues past a failing symbol`() = runTest {
        val ai = object : AiClient {
            override val name = "fake"
            override suspend fun generate(prompt: String): AiResponse =
                if (prompt.contains("INFY")) throw com.example.service.AiGenerationException("boom") else FakeAi().generate(prompt)
        }
        val store = FakeStore()
        val provider = MockFinancialDataProviderImpl()
        com.example.scheduler.CompanyRefreshJob(provider, service(ai, store), 1000).runOnce()
        assertNotNull(store.rows["TCS|${PromptBuilder.VERSION}|fake"])
        assertNull(store.rows["INFY|${PromptBuilder.VERSION}|fake"])
    }
}

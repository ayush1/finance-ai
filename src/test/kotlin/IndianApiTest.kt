package com.example

import com.example.ingestion.IndianApiClient
import com.example.provider.IndianApiFinancialDataProvider
import com.example.provider.IndianApiMapper
import com.example.service.FinancialDataException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IndianApiTest {
    private val fixture: String =
        javaClass.getResource("/fixtures/tata_steel.json")!!.readText()
    private val root: JsonObject = Json.parseToJsonElement(fixture).jsonObject

    private fun client(engine: MockEngine) =
        IndianApiClient("secret", "https://api.test", HttpClient(engine), maxAttempts = 3, backoffMillis = 0)

    @Test
    fun `maps the real Tata Steel response onto all seven dimensions`() {
        val d = assertNotNull(IndianApiMapper.map("TATASTEEL", root))
        assertEquals("Tata Steel", d.companyName)
        assertEquals("Iron & Steel", d.industry)
        assertEquals(232139.94, d.business.revenue)
        assertEquals(9.02, d.business.operatingMargin)
        assertEquals(11.17, d.growth.revenueGrowth)
        assertEquals(70.34, d.growth.earningsGrowth)
        assertEquals(5, d.growth.revenueHistory.size)
        assertEquals(232139.94, d.growth.revenueHistory.last())
        assertEquals(11.68, d.profitability.roe)
        assertEquals(5.77, d.profitability.roce)
        assertEquals(35064.46, d.cashFlow.operatingCashFlow)
        assertEquals(14559.05, d.cashFlow.capex)
        assertEquals(35064.46 - 14559.05, d.cashFlow.freeCashFlow, 0.001)
        assertEquals(0.99, d.debt.debtToEquity)
        assertEquals(4.41, d.debt.interestCoverage)
        assertEquals(92381.68, d.debt.totalDebt)
        assertEquals(19.81, d.valuation.pe)
        assertEquals(1.92, d.valuation.pb)
        assertEquals(32.94, d.ownership.promoterHolding)
        assertEquals(17.72, d.ownership.fiiHolding)
        assertEquals(17.72 + 16.12, d.ownership.institutionalHolding!!, 0.001)
        assertNull(d.ownership.promoterPledged)
    }

    @Test
    fun `peer metrics come from the peer list in the response`() {
        val peers = IndianApiMapper.map("TATASTEEL", root)!!.peers
        assertTrue(peers.roe.size >= 3 && peers.netMargin.size >= 3 && peers.pe.size >= 3)
        assertTrue(peers.pe.all { it > 0 })
    }

    @Test
    fun `payload without a company is treated as unknown`() {
        assertNull(IndianApiMapper.map("X", buildJsonObject { put("message", "not found") }))
    }

    @Test
    fun `missing required metrics fail loudly instead of defaulting to zero`() {
        val ex = assertFailsWith<FinancialDataException> {
            IndianApiMapper.map("X", buildJsonObject { put("companyName", "X Ltd") })
        }
        assertTrue(ex.message!!.contains("revenue") && ex.message!!.contains("pe"), ex.message)
    }

    @Test
    fun `client sends api key and company name`() = runTest {
        var key: String? = null
        var url = ""
        val c = client(MockEngine { req ->
            key = req.headers["x-api-key"]
            url = req.url.toString()
            respond(fixture, HttpStatusCode.OK)
        })
        assertNotNull(c.fetchStock("Tata Steel"))
        assertEquals("secret", key)
        assertEquals("https://api.test/stock?name=Tata+Steel", url)
    }

    @Test
    fun `client returns null on 404`() = runTest {
        assertNull(client(MockEngine { respond("", HttpStatusCode.NotFound) }).fetchStock("Nope"))
    }

    @Test
    fun `client retries 429 then succeeds`() = runTest {
        var calls = 0
        val c = client(MockEngine { if (++calls < 3) respond("", HttpStatusCode.TooManyRequests) else respond(fixture, HttpStatusCode.OK) })
        assertNotNull(c.fetchStock("Tata Steel"))
        assertEquals(3, calls)
    }

    @Test
    fun `client retries IO errors and then gives up`() = runTest {
        var calls = 0
        val c = client(MockEngine { calls++; throw IOException("down") })
        assertFailsWith<FinancialDataException> { c.fetchStock("Tata Steel") }
        assertEquals(3, calls)
    }

    @Test
    fun `client does not retry a rejected api key`() = runTest {
        var calls = 0
        val c = client(MockEngine { calls++; respond("", HttpStatusCode.Unauthorized) })
        assertFailsWith<FinancialDataException> { c.fetchStock("Tata Steel") }
        assertEquals(1, calls)
    }

    @Test
    fun `provider caches within ttl and refetches after it`() = runTest {
        var calls = 0
        var now = 0L
        val provider = IndianApiFinancialDataProvider(
            client(MockEngine { calls++; respond(fixture, HttpStatusCode.OK) }),
            mapOf("tatasteel" to "Tata Steel"),
            cacheTtlMillis = 1000,
            clock = { now }
        )
        assertEquals(listOf("TATASTEEL"), provider.symbols())
        assertNotNull(provider.getCompany("tatasteel"))
        assertNotNull(provider.getCompany("TATASTEEL"))
        assertEquals(1, calls)
        now = 2000
        assertNotNull(provider.getCompany("TATASTEEL"))
        assertEquals(2, calls)
    }

    @Test
    fun `provider does not call the api for untracked symbols`() = runTest {
        var calls = 0
        val provider = IndianApiFinancialDataProvider(
            client(MockEngine { calls++; respond(fixture, HttpStatusCode.OK) }), mapOf("TCS" to "TCS")
        )
        assertNull(provider.getCompany("UNKNOWN"))
        assertEquals(0, calls)
    }

    @Test
    fun `tracked companies config parses and rejects malformed entries`() {
        assertEquals(mapOf("A" to "Alpha Ltd", "B" to "Beta"), parseTrackedCompanies(" a = Alpha Ltd , B=Beta"))
        assertTrue(parseTrackedCompanies(null).containsKey("TATASTEEL"))
        assertFailsWith<IllegalStateException> { parseTrackedCompanies("NOEQUALS") }
    }
}

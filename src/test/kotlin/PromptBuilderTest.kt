package com.example

import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.provider.FakeFinancialDataProvider
import kotlinx.coroutines.future.await
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromptBuilderTest {
    private suspend fun prompt(symbol: String): String {
        val data = FakeFinancialDataProvider().getCompany(symbol)!!
        return PromptBuilder().build(FinancialAnalyzer().analyze(data).await())
    }

    @Test
    fun `prompt contains real figures and peer medians`() = runTest {
        val p = prompt("INFY")
        println(p)
        assertTrue(p.contains("earns about 27.0 a year"), p)
        assertTrue(p.contains("owes 0.04 for every 1"), p)
        assertTrue(p.contains("25.0 times one year of profit"), p)
        assertTrue(p.contains("Typical similar company"), p)
        assertTrue(p.contains("about 17.0 as profit"), p)
        assertTrue(p.contains("earn about 24.0 a year"), p)
        assertTrue(p.contains("about 26.0 times one year of profit"), p)
    }

    @Test
    fun `no similar-company line when peer data is missing`() = runTest {
        assertFalse(prompt("TCS").contains("Typical similar company"))
    }

    @Test
    fun `missing optional metrics are omitted instead of shown as zero`() = runTest {
        val p = prompt("INFY")
        assertFalse(p.contains("0.0 times"), p)
    }

    @Test
    fun `same input gives same prompt so change detection is stable`() = runTest {
        assertTrue(prompt("TCS") == prompt("TCS"))
    }

    @Test
    fun `facts shown to the model contain no finance jargon`() = runTest {
        val facts = prompt("INFY").substringBefore("Explain this company")
        listOf("ROE", "ROCE", "P/E", "P/B", "PEG", "CAGR", "EBITDA", "debt/equity", "interest cover", "current ratio", "YoY", "median")
            .forEach { assertFalse(facts.contains(it), "facts contain '$it':\n$facts") }
    }
}

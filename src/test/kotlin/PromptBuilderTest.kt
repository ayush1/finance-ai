package com.example

import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.provider.MockFinancialDataProviderImpl
import kotlinx.coroutines.future.await
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromptBuilderTest {
    private suspend fun prompt(symbol: String): String {
        val data = MockFinancialDataProviderImpl().getCompany(symbol)!!
        return PromptBuilder().build(FinancialAnalyzer().analyze(data).await())
    }

    @Test
    fun `prompt contains real figures and peer medians`() = runTest {
        val p = prompt("INFY")
        println(p)
        assertTrue(p.contains("ROE 27.0%"), p)
        assertTrue(p.contains("debt/equity 0.04"), p)
        assertTrue(p.contains("P/E 25.0x"), p)
        assertTrue(p.contains("Peer medians"), p)
    }

    @Test
    fun `missing optional metrics are omitted instead of shown as zero`() = runTest {
        val p = prompt("INFY")
        assertFalse(p.contains("EV/Rev"), p)
        assertFalse(p.contains("0.0x"), p)
    }

    @Test
    fun `same input gives same prompt so change detection is stable`() = runTest {
        assertTrue(prompt("TCS") == prompt("TCS"))
    }
}

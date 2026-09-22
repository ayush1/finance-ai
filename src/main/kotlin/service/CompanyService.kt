package com.example.service

import com.example.ai.OpenAiClient
import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.model.CompanyExplanation
import com.example.provider.FinancialDataProvider
import java.util.concurrent.CompletableFuture

class CompanyService(
    private val financialDataProvider: FinancialDataProvider,
    private val financialAnalyzer: FinancialAnalyzer,
    private val promptBuilder: PromptBuilder,
    private val aiClient: OpenAiClient
) {
    /**
     * Public API: Explain a company based on its symbol
     * Asynchronous - returns CompletableFuture for non-blocking execution
     */
    fun explainCompany(symbol: String): CompletableFuture<CompanyExplanation> {
        // Step 1: Get financial data
        val financialData = financialDataProvider.getCompany(symbol)

        // Step 2: Analyze financials asynchronously
        return financialAnalyzer.analyze(financialData).thenApply { intelligence ->
            // Step 3: Build prompt from intelligence
            val prompt = promptBuilder.build(intelligence)

            // Step 4: Call AI
            val aiResponse = aiClient.generate(prompt)

            // Step 5: Return explanation
            CompanyExplanation(
                symbol = symbol,
                company = financialData.companyName,
                explanation = aiResponse.summary
            )
        }
    }
}
package com.example.service

import com.example.ai.OpenAiClient
import com.example.ai.PromptBuilder
import com.example.model.CompanyExplanation
import com.example.provider.FinancialDataProvider

class CompanyService(
    private val financialDataProvider: FinancialDataProvider,
    private val promptBuilder: PromptBuilder,
    private val aiClient: OpenAiClient
) {
    /**
     * Public API: Explain a company based on its symbol
     * This is the only method external callers should use
     */
    fun explainCompany(symbol: String): CompanyExplanation {
        // Step 1: Get financial data (mocked for Week 1)
        val financialData = financialDataProvider.getCompany(symbol)

        // Step 2: Build prompt
        val prompt = promptBuilder.build(financialData)

        // Step 3: Call AI
        val aiResponse = aiClient.generate(prompt)

        // Step 4: Return explanation
        return CompanyExplanation(
            symbol = symbol,
            company = financialData.companyName,
            explanation = aiResponse.summary
        )
    }
}
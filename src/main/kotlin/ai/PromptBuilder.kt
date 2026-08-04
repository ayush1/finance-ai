package com.example.ai

import com.example.model.CompanyFinancialData

class PromptBuilder {
    fun build(financialData: CompanyFinancialData): String {
        return """
            |Analyze the following company's financial data and provide a concise explanation:
            |
            |Company: ${financialData.companyName} (${financialData.symbol})
            |
            |Financial Metrics:
            |- Revenue Growth: $${financialData.revenueGrowth}M
            |- ROE: $${financialData.roe}
            |- ROCE: $${financialData.roce}
            |- debtToEquity: $${financialData.debtToEquity}
            |- CashFlow: $${financialData.cashFlowPositive}
            |- Operating Margin: $${financialData.operatingMargin}M
            |- Promoter Holding: $${financialData.promoterHolding}M
            |- P/E Ratio: ${financialData.pe}
            |
            |IMPORTANT: You must respond ONLY with valid JSON in the following format, with no additional text:
            |{
            |  "summary": "A brief overview of the company's financial health",
            |  "strengths": ["strength1", "strength2", "strength3"],
            |  "risks": ["risk1", "risk2"],
            |  "thingsToWatch": ["thing1", "thing2"]
            |}
        """.trimMargin()
    }
}
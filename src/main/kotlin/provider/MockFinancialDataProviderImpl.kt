package com.example.provider

import com.example.model.CompanyFinancialData

class MockFinancialDataProviderImpl : FinancialDataProvider {
    override fun getCompany(symbol: String): CompanyFinancialData {
        // Mock data - replace with repository call later
        return when (symbol.uppercase()) {
            "INFY" -> CompanyFinancialData(
                symbol = "INFY",
                companyName = "Infosys Limited",
                revenueGrowth = 18.0,
                roe = 27.0,
                roce = 31.0,
                debtToEquity = 0.04,
                cashFlowPositive = true,
                operatingMargin = 31.0,
                promoterHolding = 72.0,
                pe = 25.0
            )
            "TCS" -> CompanyFinancialData(
                symbol = "TCS",
                companyName = "Tata Consultancy Services",
                revenueGrowth = 15.0,
                roe = 25.0,
                roce = 28.0,
                debtToEquity = 0.06,
                cashFlowPositive = true,
                operatingMargin = 25.0,
                promoterHolding = 65.0,
                pe = 28.0
            )
            else -> CompanyFinancialData(
                symbol = symbol,
                companyName = symbol,
                revenueGrowth = 0.0,
                roe = 0.0,
                roce = 0.0,
                debtToEquity = 0.0,
                cashFlowPositive = false,
                operatingMargin = 0.0,
                promoterHolding = 0.0,
                pe = 20.0
            )
        }
    }
}
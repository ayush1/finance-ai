package com.example.provider

import com.example.model.CompanyFinancialData
import com.example.model.domain.*

class MockFinancialDataProviderImpl : FinancialDataProvider {
    override fun getCompany(symbol: String): CompanyFinancialData {
        // Mock data organized by 7 dimensions
        return when (symbol.uppercase()) {
            "INFY" -> CompanyFinancialData(
                symbol = "INFY",
                companyName = "Infosys Limited",
                industry = "IT Services",
                business = BusinessInputs(
                    revenue = 22000.0,
                    operatingMargin = 31.0,
                    netMargin = 21.0,
                    segmentDiversity = 4
                ),
                growth = GrowthInputs(
                    revenueGrowth = 18.0,
                    revenueHistory = listOf(16000.0, 18000.0, 20000.0, 22000.0),
                    earningsGrowth = 20.0
                ),
                profitability = ProfitabilityInputs(
                    roe = 27.0,
                    roce = 31.0,
                    operatingMargin = 31.0,
                    netMargin = 21.0,
                    profitHistory = listOf(22.0, 24.0, 26.0, 27.0)
                ),
                cashFlow = CashFlowInputs(
                    operatingCashFlow = 4500.0,
                    freeCashFlow = 3800.0,
                    capex = 700.0,
                    ocfToNetIncome = 1.2,
                    cashFlowHistory = listOf(3800.0, 4100.0, 4300.0, 4500.0)
                ),
                debt = DebtInputs(
                    debtToEquity = 0.04,
                    interestCoverage = 125.0,
                    currentRatio = 2.1,
                    totalDebt = 800.0,
                    equity = 20000.0,
                    debtHistory = listOf(0.06, 0.05, 0.04, 0.04)
                ),
                valuation = ValuationInputs(
                    pe = 25.0,
                    pb = 8.5,
                    peg = 1.4,
                    dividendYield = 1.5,
                    priceToSales = 2.1
                ),
                ownership = OwnershipInputs(
                    promoterHolding = 72.0,
                    institutionalHolding = 18.0,
                    promoterPledged = 5.0,
                    fiiHolding = 12.0
                )
            )
            "TCS" -> CompanyFinancialData(
                symbol = "TCS",
                companyName = "Tata Consultancy Services",
                industry = "IT Services",
                business = BusinessInputs(
                    revenue = 26000.0,
                    operatingMargin = 25.0,
                    netMargin = 18.0,
                    segmentDiversity = 5
                ),
                growth = GrowthInputs(
                    revenueGrowth = 15.0,
                    revenueHistory = listOf(20000.0, 22000.0, 24000.0, 26000.0),
                    earningsGrowth = 16.0
                ),
                profitability = ProfitabilityInputs(
                    roe = 25.0,
                    roce = 28.0,
                    operatingMargin = 25.0,
                    netMargin = 18.0,
                    profitHistory = listOf(21.0, 23.0, 24.0, 25.0)
                ),
                cashFlow = CashFlowInputs(
                    operatingCashFlow = 5200.0,
                    freeCashFlow = 4600.0,
                    capex = 600.0,
                    ocfToNetIncome = 1.15,
                    cashFlowHistory = listOf(4400.0, 4700.0, 5000.0, 5200.0)
                ),
                debt = DebtInputs(
                    debtToEquity = 0.06,
                    interestCoverage = 95.0,
                    currentRatio = 1.9,
                    totalDebt = 1200.0,
                    equity = 20000.0,
                    debtHistory = listOf(0.07, 0.065, 0.06, 0.06)
                ),
                valuation = ValuationInputs(
                    pe = 28.0,
                    pb = 9.2,
                    peg = 1.75,
                    dividendYield = 1.2,
                    priceToSales = 2.4
                ),
                ownership = OwnershipInputs(
                    promoterHolding = 65.0,
                    institutionalHolding = 22.0,
                    promoterPledged = 8.0,
                    fiiHolding = 15.0
                )
            )
            else -> CompanyFinancialData(
                symbol = symbol,
                companyName = symbol,
                industry = "Unknown",
                business = BusinessInputs(
                    revenue = 0.0,
                    operatingMargin = 0.0,
                    netMargin = 0.0,
                    segmentDiversity = 1
                ),
                growth = GrowthInputs(
                    revenueGrowth = 0.0,
                    revenueHistory = emptyList()
                ),
                profitability = ProfitabilityInputs(
                    roe = 0.0,
                    roce = 0.0,
                    operatingMargin = 0.0,
                    netMargin = 0.0,
                    profitHistory = emptyList()
                ),
                cashFlow = CashFlowInputs(
                    operatingCashFlow = 0.0,
                    freeCashFlow = 0.0,
                    capex = 0.0,
                    ocfToNetIncome = 0.0,
                    cashFlowHistory = emptyList()
                ),
                debt = DebtInputs(
                    debtToEquity = 0.0,
                    interestCoverage = 0.0,
                    currentRatio = 0.0,
                    totalDebt = 0.0,
                    equity = 0.0,
                    debtHistory = emptyList()
                ),
                valuation = ValuationInputs(
                    pe = 20.0,
                    pb = 1.0
                ),
                ownership = OwnershipInputs(
                    promoterHolding = 0.0
                )
            )
        }
    }
}
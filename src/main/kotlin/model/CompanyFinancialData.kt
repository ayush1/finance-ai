package com.example.model

import com.example.model.domain.*

/**
 * Comprehensive financial data organized by 7 dimensions
 * Each dimension contains raw inputs, historical data, and metadata
 */
data class CompanyFinancialData(
    val symbol: String,
    val companyName: String,
    val industry: String,                         // For peer comparison
    val marketCap: Double? = null,
    val retrievedAt: Long = System.currentTimeMillis(),
    
    // 7 Dimensions
    val business: BusinessInputs,
    val growth: GrowthInputs,
    val profitability: ProfitabilityInputs,
    val cashFlow: CashFlowInputs,
    val debt: DebtInputs,
    val valuation: ValuationInputs,
    val ownership: OwnershipInputs,

    val peers: PeerData = PeerData()
)
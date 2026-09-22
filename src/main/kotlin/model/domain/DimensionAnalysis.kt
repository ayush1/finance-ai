package com.example.model.domain

/**
 * Generic dimension analysis
 * Represents the complete analysis pipeline for one financial dimension:
 * Raw Inputs → Derived Metrics → Historical Trends → Peer Comparison → Evidence → Assessment
 */
data class DimensionAnalysis<T>(
    val dimension: String,                        // "Business", "Growth", "Profitability", etc.
    val rawInputs: T,                             // Raw data from financial statements
    val derivedMetrics: Map<String, Double>,      // Calculated metrics (e.g., CAGR, volatility)
    val historicalTrends: TrendSummary,          // Time series analysis
    val peerComparison: PeerComparison,          // How this company ranks vs peers
    val evidence: List<Evidence>,                 // Which metrics support the assessment
    val assessment: Assessment                    // Final assessment with rating & percentile
)

/**
 * Raw inputs for Business dimension
 */
data class BusinessInputs(
    val revenue: Double,
    val operatingMargin: Double,
    val netMargin: Double,
    val segmentDiversity: Int = 1  // Number of revenue segments
)

/**
 * Raw inputs for Growth dimension
 */
data class GrowthInputs(
    val revenueGrowth: Double,                    // Latest YoY growth %
    val revenueHistory: List<Double>,             // 5 years of revenue
    val earningsGrowth: Double? = null            // Latest YoY earnings growth %
)

/**
 * Raw inputs for Profitability dimension
 */
data class ProfitabilityInputs(
    val roe: Double,                              // Return on Equity %
    val roce: Double,                             // Return on Capital Employed %
    val operatingMargin: Double,
    val netMargin: Double,
    val profitHistory: List<Double>               // Historical net profit/equity
)

/**
 * Raw inputs for Cash Flow dimension
 */
data class CashFlowInputs(
    val operatingCashFlow: Double,
    val freeCashFlow: Double,
    val capex: Double,
    val ocfToNetIncome: Double,                   // OCF / Net Income ratio
    val cashFlowHistory: List<Double>             // Historical OCF
)

/**
 * Raw inputs for Debt dimension
 */
data class DebtInputs(
    val debtToEquity: Double,
    val interestCoverage: Double,                 // EBIT / Interest
    val currentRatio: Double,                     // Current Assets / Current Liabilities
    val totalDebt: Double,
    val equity: Double,
    val debtHistory: List<Double>                 // Historical D/E
)

/**
 * Raw inputs for Valuation dimension
 */
data class ValuationInputs(
    val pe: Double,
    val pb: Double,
    val peg: Double? = null,                      // PE / Growth rate
    val dividendYield: Double? = null,
    val priceToSales: Double? = null,
    val enterpriseValueToRevenue: Double? = null
)

/**
 * Raw inputs for Ownership dimension
 */
data class OwnershipInputs(
    val promoterHolding: Double,                  // %
    val institutionalHolding: Double? = null,    // %
    val promoterPledged: Double? = null,          // % of promoter holding that's pledged
    val promoterLockIn: Boolean = false,
    val fiiHolding: Double? = null                // Foreign Institutional Investors %
)

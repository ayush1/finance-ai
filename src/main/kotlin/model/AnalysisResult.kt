package com.example.model

/**
 * Raw analysis result from individual analyzer
 * Contains actual metrics before peer comparison
 */
data class AnalysisResult(
    val metric: String,
    val value: Double,
    val historicalTrend: List<Double> = emptyList()  // Previous years for trend analysis
)

/**
 * Revenue analysis from RevenueAnalyzer
 */
data class RevenueAnalysis(
    val currentGrowth: Double,
    val historicalGrowth: List<Double> = emptyList(),
    val averageHistoricalGrowth: Double = 0.0
)

/**
 * Debt analysis from DebtAnalyzer
 */
data class DebtAnalysis(
    val debtToEquity: Double,
    val historicalDebtToEquity: List<Double> = emptyList(),
    val averageHistoricalDebtToEquity: Double = 0.0
)

/**
 * Profitability analysis from ProfitabilityAnalyzer
 */
data class ProfitabilityAnalysis(
    val roe: Double,
    val operatingMargin: Double,
    val historicalRoe: List<Double> = emptyList(),
    val historicalOperatingMargin: List<Double> = emptyList(),
    val averageHistoricalRoe: Double = 0.0,
    val averageHistoricalOperatingMargin: Double = 0.0
)

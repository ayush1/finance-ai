package com.example.model

/**
 * Industry-wide peer metrics
 * Used for comparison and benchmarking
 */
data class IndustryPeerMetrics(
    val averageRevenueGrowth: Double,
    val revenueGrowthStdDev: Double,
    val averageDebtToEquity: Double,
    val debtToEquityStdDev: Double,
    val averageRoe: Double,
    val roeStdDev: Double,
    val averageOperatingMargin: Double,
    val operatingMarginStdDev: Double
)

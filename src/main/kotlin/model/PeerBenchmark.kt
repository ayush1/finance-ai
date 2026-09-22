package com.example.model

/**
 * Peer benchmark data for comparative analysis
 * Contains industry/competitor metrics
 */
data class PeerBenchmark(
    val metric: String,
    val industryAverage: Double,
    val industryMedian: Double,
    val industryPercentile: Double,  // Where does this company stand (0-100)
    val peer75thPercentile: Double,
    val peer25thPercentile: Double
)

/**
 * Assessment based on peer comparison
 */
data class PeerComparativeAssessment(
    val revenueAssessment: String,
    val revenuePercentile: Double,
    val debtAssessment: String,
    val debtPercentile: Double,
    val profitabilityAssessment: String,
    val profitabilityPercentile: Double
)

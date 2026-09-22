package com.example.model.domain

/**
 * Evidence supporting a dimensional assessment
 * Tracks which specific metrics/data points led to a conclusion
 */
data class Evidence(
    val metric: String,              // e.g., "Revenue Growth", "Debt-to-Equity Ratio"
    val value: Double,               // Actual value
    val benchmark: Double? = null,   // Peer average or threshold
    val rating: String,              // "Positive", "Negative", "Neutral", "Critical"
    val rationale: String            // Explanation: "20% growth is 2x peer average"
)

/**
 * Peer comparison context
 */
data class PeerComparison(
    val percentile: Double,          // 0-100 where company ranks in peers
    val peerAverage: Double,         // Average of peer group
    val peerMedian: Double,          // Median of peer group
    val peerStdDev: Double,          // Standard deviation
    val score: Double,               // Normalized score (0-100)
    val relativeToAverage: Double    // Company value / peer average (1.0 = equal)
)

/**
 * Assessment for a single dimension
 */
data class Assessment(
    val rating: String,              // "Excellent", "Good", "Average", "Concerning", "Critical"
    val percentile: Double,          // 0-100
    val confidence: Double,          // 0.0-1.0: how confident are we in this assessment?
    val summary: String              // Brief human-readable summary
)

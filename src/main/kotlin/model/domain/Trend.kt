package com.example.model.domain

/**
 * Represents a single data point in a time series trend
 */
data class Trend(
    val year: Int,
    val value: Double,
    val yearOverYearChange: Double? = null  // % change from previous year
)

/**
 * Summary of trend analysis
 */
data class TrendSummary(
    val values: List<Trend>,
    val average: Double,
    val median: Double,
    val volatility: Double,  // Standard deviation
    val trend: String,       // "Improving", "Declining", "Stable"
    val cagr: Double? = null // Compound Annual Growth Rate (if applicable)
)

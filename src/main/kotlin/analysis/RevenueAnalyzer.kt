package com.example.analysis

import com.example.model.RevenueAnalysis

class RevenueAnalyzer {
    /**
     * Analyze revenue data without hardcoded thresholds
     * Returns raw metrics + historical trends for peer benchmarking
     */
    fun analyze(
        revenueGrowth: Double,
        historicalGrowth: List<Double> = emptyList()
    ): RevenueAnalysis {
        val avgHistorical = if (historicalGrowth.isNotEmpty()) {
            historicalGrowth.average()
        } else {
            0.0
        }

        return RevenueAnalysis(
            currentGrowth = revenueGrowth,
            historicalGrowth = historicalGrowth,
            averageHistoricalGrowth = avgHistorical
        )
    }
}
package com.example.analysis

import com.example.model.IndustryPeerMetrics

/** Supplies peer values for benchmarking (currently mock/placeholder data). */
class PeerBenchmarkingService {

    /**
     * Fetch mock peer values for a given metric and industry.
     * This generates deterministic mock peer lists using industry averages/stddev when available
     * or relative to the company value when not.
     */
    fun fetchPeerValues(metric: String, industry: String, companyValue: Double): List<Double> {
        val m = getDefaultIndustryMetrics()
        return when (metric.lowercase()) {
            "revenue" -> listOf(0.5, 0.7, 0.85, 0.95, 1.05, 1.2, 1.4, 1.7, 2.0).map { (companyValue * it).coerceAtLeast(0.0) }
            "revenuegrowth", "revenue_growth", "revenue-growth" -> {
                val avg = m.averageRevenueGrowth
                val sd = m.revenueGrowthStdDev.coerceAtLeast(0.1)
                (-4..4).map { i -> (avg + i * sd).coerceAtLeast(0.0) }
            }
            "roe" -> {
                val avg = m.averageRoe
                val sd = m.roeStdDev.coerceAtLeast(0.1)
                (-4..4).map { i -> (avg + i * sd).coerceAtLeast(0.0) }
            }
            "operatingmargin", "operating_margin", "operating-margin" -> {
                val avg = m.averageOperatingMargin
                val sd = m.operatingMarginStdDev.coerceAtLeast(0.1)
                (-4..4).map { i -> (avg + i * sd).coerceAtLeast(0.0) }
            }
            "debtequity", "debttoequity", "debt-to-equity", "debt_to_equity" -> {
                val avg = m.averageDebtToEquity
                val sd = m.debtToEquityStdDev.coerceAtLeast(0.01)
                (-4..4).map { i -> (avg + i * sd).coerceAtLeast(0.0) }
            }
            "pe", "priceearnings", "price_to_earnings" -> {
                // No industry PE mock available; create peers around company PE
                listOf(0.6, 0.8, 0.9, 0.95, 1.05, 1.2, 1.4, 1.6, 2.0).map { (companyValue * it).coerceAtLeast(0.0) }
            }
            else -> {
                // Fallback: build peers around the company value
                listOf(0.8, 0.9, 0.95, 1.0, 1.05, 1.1, 1.25, 1.5, 2.0).map { (companyValue * it).coerceAtLeast(0.0) }
            }
        }
    }

    // Placeholder industry stats until a real peer-data source is wired in.
    private fun getDefaultIndustryMetrics() = IndustryPeerMetrics(
        averageRevenueGrowth = 12.0, revenueGrowthStdDev = 4.0,
        averageDebtToEquity = 0.5, debtToEquityStdDev = 0.3,
        averageRoe = 18.0, roeStdDev = 6.0,
        averageOperatingMargin = 20.0, operatingMarginStdDev = 6.0
    )
}

package com.example.analysis

import com.example.ai.OpenAiClient
import com.example.ai.PromptBuilder
import com.example.model.DebtAnalysis
import com.example.model.IndustryPeerMetrics
import com.example.model.PeerComparativeAssessment
import com.example.model.ProfitabilityAnalysis
import com.example.model.RevenueAnalysis

/**
 * Peer Benchmarking Service
 * Compares company metrics against industry peers/benchmarks
 * Uses AI to generate data-driven assessments based on actual metrics
 */
class PeerBenchmarkingService(
    private val aiClient: OpenAiClient = OpenAiClient()
) {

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

    /**
     * Generates comparative assessment based on peer benchmarks
     * Uses AI to analyze percentile rankings and generate assessments
     */
    fun benchmark(
        revenueAnalysis: RevenueAnalysis,
        debtAnalysis: DebtAnalysis,
        profitabilityAnalysis: ProfitabilityAnalysis,
        industryPeerMetrics: IndustryPeerMetrics
    ): PeerComparativeAssessment {

        val revenuePercentile = calculateRevenuePercentile(revenueAnalysis, industryPeerMetrics)
        val revenueAssessment = assessMetricWithAI(
            "revenue growth",
            revenuePercentile,
            revenueAnalysis.currentGrowth,
            industryPeerMetrics.averageRevenueGrowth
        )

        val debtPercentile = calculateDebtPercentile(debtAnalysis, industryPeerMetrics)
        val debtAssessment = assessMetricWithAI(
            "debt-to-equity ratio",
            debtPercentile,
            debtAnalysis.debtToEquity,
            industryPeerMetrics.averageDebtToEquity
        )

        val profitabilityPercentile = calculateProfitabilityPercentile(profitabilityAnalysis, industryPeerMetrics)
        val profitabilityAssessment = assessMetricWithAI(
            "profitability (ROE and operating margin)",
            profitabilityPercentile,
            profitabilityAnalysis.roe,
            industryPeerMetrics.averageRoe
        )

        return PeerComparativeAssessment(
            revenueAssessment = revenueAssessment,
            revenuePercentile = revenuePercentile,
            debtAssessment = debtAssessment,
            debtPercentile = debtPercentile,
            profitabilityAssessment = profitabilityAssessment,
            profitabilityPercentile = profitabilityPercentile
        )
    }

    private fun calculateRevenuePercentile(
        analysis: RevenueAnalysis,
        metrics: IndustryPeerMetrics
    ): Double {
        val growthComparison = analysis.currentGrowth - metrics.averageRevenueGrowth
        val stdDev = metrics.revenueGrowthStdDev

        return if (stdDev > 0) {
            val zScore = growthComparison / stdDev
            Math.min(100.0, Math.max(0.0, 50 + (zScore * 15)))
        } else {
            50.0
        }
    }

    private fun calculateDebtPercentile(
        analysis: DebtAnalysis,
        metrics: IndustryPeerMetrics
    ): Double {
        val debtComparison = metrics.averageDebtToEquity - analysis.debtToEquity
        val stdDev = metrics.debtToEquityStdDev

        return if (stdDev > 0) {
            val zScore = debtComparison / stdDev
            Math.min(100.0, Math.max(0.0, 50 + (zScore * 15)))
        } else {
            50.0
        }
    }

    private fun calculateProfitabilityPercentile(
        analysis: ProfitabilityAnalysis,
        metrics: IndustryPeerMetrics
    ): Double {
        val roeComparison = analysis.roe - metrics.averageRoe
        val marginComparison = analysis.operatingMargin - metrics.averageOperatingMargin

        val roePercentile = if (metrics.roeStdDev > 0) {
            50 + ((roeComparison / metrics.roeStdDev) * 15)
        } else {
            50.0
        }

        val marginPercentile = if (metrics.operatingMarginStdDev > 0) {
            50 + ((marginComparison / metrics.operatingMarginStdDev) * 15)
        } else {
            50.0
        }

        val avgPercentile = (roePercentile + marginPercentile) / 2
        return Math.min(100.0, Math.max(0.0, avgPercentile))
    }

    private fun assessMetricWithAI(
        metricName: String,
        percentile: Double,
        companyValue: Double,
        industryAverage: Double
    ): String {
        val assessmentPrompt = """
            Based on the following peer benchmark data, provide a brief one-line assessment (10-15 words max):
            
            Metric: $metricName
            Company Value: $companyValue
            Industry Average: $industryAverage
            Percentile Rank: $percentile (0-100 scale, where 100 is best)
            
            Assessment (concise, factual, no recommendations):
        """.trimIndent()
        
        val response = aiClient.generate(assessmentPrompt)
        return response.summary.trim()
    }
}

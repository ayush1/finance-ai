package com.example.analysis

import com.example.model.domain.*
import java.util.concurrent.CompletableFuture

/**
 * Analyzes Growth dimension: revenue growth rate, consistency, momentum
 */
class GrowthAnalyzer : DimensionAnalyzer<GrowthInputs>() {
    
    override fun analyze(
        inputs: GrowthInputs,
        peerData: List<Double>?
    ): CompletableFuture<DimensionAnalysis<GrowthInputs>> {
        return async {
        val derivedMetrics = mutableMapOf(
            "currentGrowth" to inputs.revenueGrowth,
            "growthConsistency" to calculateGrowthConsistency(inputs.revenueHistory),
            "growthAcceleration" to calculateGrowthAcceleration(inputs.revenueHistory)
        )
        
        if (inputs.earningsGrowth != null) {
            derivedMetrics["earningsGrowth"] = inputs.earningsGrowth
        }
        
        val cagr = calculateCAGR(inputs.revenueHistory)
        if (cagr != null) {
            derivedMetrics["cagr"] = cagr
        }
        
        // Use revenue growth for peer comparison
        val peerComparison = if (peerData != null && peerData.isNotEmpty()) {
            buildPeerComparison(inputs.revenueGrowth, peerData)
        } else {
            buildPeerComparison(inputs.revenueGrowth, listOf(inputs.revenueGrowth))
        }
        
        val trendSummary = if (inputs.revenueHistory.isNotEmpty()) {
            buildTrendSummary(inputs.revenueHistory)
        } else {
            TrendSummary(
                values = emptyList(),
                average = inputs.revenueGrowth,
                median = inputs.revenueGrowth,
                volatility = 0.0,
                trend = "Insufficient Data"
            )
        }
        
        val evidence = buildEvidence(inputs, derivedMetrics, peerComparison)
        
        val assessment = buildAssessment(
            percentile = peerComparison.percentile,
            confidence = if (inputs.revenueHistory.size >= 3) 0.9 else 0.6,
            summary = "Revenue growing at ${String.format("%.1f", inputs.revenueGrowth)}% (${trendSummary.trend})"
        )
        
        DimensionAnalysis(
            dimension = "Growth",
            rawInputs = inputs,
            derivedMetrics = derivedMetrics,
            historicalTrends = trendSummary,
            peerComparison = peerComparison,
            evidence = evidence,
            assessment = assessment
        )
        }
    }
    
    private fun calculateGrowthConsistency(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        
        val yearOverYearGrowths = mutableListOf<Double>()
        for (i in 1 until values.size) {
            if (values[i-1] > 0) {
                yearOverYearGrowths.add(((values[i] - values[i-1]) / values[i-1]) * 100.0)
            }
        }
        
        if (yearOverYearGrowths.isEmpty()) return 0.0
        
        // Lower volatility = higher consistency
        val volatility = calculateVolatility(yearOverYearGrowths)
        val avgGrowth = yearOverYearGrowths.average()
        
        // Coefficient of variation: lower is better
        return if (avgGrowth != 0.0) {
            100.0 - (volatility / avgGrowth.coerceAtLeast(0.001)) * 100.0
        } else {
            50.0
        }.coerceIn(0.0, 100.0)
    }
    
    private fun calculateGrowthAcceleration(values: List<Double>): Double {
        if (values.size < 4) return 0.0
        
        val recent = values.takeLast(2)
        val older = values.dropLast(2).takeLast(2)
        
        if (recent.size < 2 || older.size < 2) return 0.0
        
        val recentGrowth = ((recent[1] - recent[0]) / recent[0]) * 100.0
        val olderGrowth = ((older[1] - older[0]) / older[0]) * 100.0
        
        return recentGrowth - olderGrowth  // Positive = accelerating, negative = decelerating
    }
    
    private fun buildEvidence(
        inputs: GrowthInputs,
        derivedMetrics: Map<String, Double>,
        peerComparison: PeerComparison
    ): List<Evidence> {
        val evidence = mutableListOf<Evidence>()
        
        evidence.add(
            createEvidence(
                metric = "Revenue Growth",
                value = inputs.revenueGrowth,
                benchmark = peerComparison.peerAverage,
                rationale = "Revenue growth: ${String.format("%.1f", inputs.revenueGrowth)}% (peer average: ${String.format("%.1f", peerComparison.peerAverage)}%)"
            )
        )
        
        val cagr = derivedMetrics["cagr"]
        if (cagr != null && inputs.revenueHistory.size >= 3) {
            evidence.add(
                createEvidence(
                    metric = "Revenue CAGR",
                    value = cagr,
                    rationale = "${inputs.revenueHistory.size}-year CAGR: ${String.format("%.1f", cagr)}%"
                )
            )
        }
        
        val consistency = derivedMetrics["growthConsistency"] ?: 0.0
        evidence.add(
            createEvidence(
                metric = "Growth Consistency",
                value = consistency,
                rationale = "Consistency score: ${String.format("%.1f", consistency)}/100 (measures YoY volatility)"
            )
        )
        
        val acceleration = derivedMetrics["growthAcceleration"] ?: 0.0
        evidence.add(
            createEvidence(
                metric = "Growth Acceleration",
                value = acceleration,
                rationale = "Recent vs historical growth delta: ${String.format("%.1f", acceleration)}% points"
            )
        )
        
        if (inputs.earningsGrowth != null) {
            evidence.add(
                createEvidence(
                    metric = "Earnings Growth",
                    value = inputs.earningsGrowth,
                    rationale = "Earnings growth: ${String.format("%.1f", inputs.earningsGrowth)}%"
                )
            )
        }
        
        return evidence
    }
}

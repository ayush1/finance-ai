package com.example.analysis

import com.example.model.domain.*
import java.util.concurrent.CompletableFuture

/**
 * Analyzes Profitability dimension: ROE, ROCE, margins
 */
class ProfitabilityAnalyzer : DimensionAnalyzer<ProfitabilityInputs>() {
    
    override fun analyze(
        inputs: ProfitabilityInputs,
        peerData: List<Double>?
    ): CompletableFuture<DimensionAnalysis<ProfitabilityInputs>> {
        return async {
        val derivedMetrics = mapOf(
            "roe" to inputs.roe,
            "roce" to inputs.roce,
            "operatingMargin" to inputs.operatingMargin,
            "netMargin" to inputs.netMargin,
            "marginQuality" to calculateMarginQuality(inputs.operatingMargin, inputs.netMargin),
            "returnQuality" to calculateReturnQuality(inputs.roe, inputs.roce)
        )
        
        // Use ROE as primary metric for profitability peer comparison
        val peerComparison = if (peerData != null && peerData.isNotEmpty()) {
            buildPeerComparison(inputs.roe, peerData)
        } else {
            buildPeerComparison(inputs.roe, listOf(inputs.roe))
        }
        
        val trendSummary = if (inputs.profitHistory.isNotEmpty()) {
            buildTrendSummary(inputs.profitHistory)
        } else {
            TrendSummary(
                values = emptyList(),
                average = inputs.roe,
                median = inputs.roe,
                volatility = 0.0,
                trend = "Insufficient Data"
            )
        }
        
        val evidence = buildEvidence(inputs, peerComparison)
        
        val assessment = buildAssessment(
            percentile = peerComparison.percentile,
            confidence = 0.85,
            summary = "ROE: ${String.format("%.1f", inputs.roe)}%, ROCE: ${String.format("%.1f", inputs.roce)}%"
        )
        
        DimensionAnalysis(
            dimension = "Profitability",
            rawInputs = inputs,
            derivedMetrics = derivedMetrics,
            historicalTrends = trendSummary,
            peerComparison = peerComparison,
            evidence = evidence,
            assessment = assessment
        )
        }
    }
    
    private fun calculateMarginQuality(operatingMargin: Double, netMargin: Double): Double {
        return if (operatingMargin > 0) {
            (netMargin / operatingMargin) * 100.0
        } else {
            0.0
        }
    }
    
    private fun calculateReturnQuality(roe: Double, roce: Double): Double {
        // If ROCE > ROE, company is using leverage effectively
        return if (roe > 0) ((roce / roe) * 100.0).coerceAtMost(150.0) else 0.0
    }
    
    private fun buildEvidence(
        inputs: ProfitabilityInputs,
        peerComparison: PeerComparison
    ): List<Evidence> {
        val evidence = mutableListOf<Evidence>()
        
        evidence.add(
            createEvidence(
                metric = "Return on Equity",
                value = inputs.roe,
                benchmark = peerComparison.peerAverage,
                rationale = "ROE: ${String.format("%.1f", inputs.roe)}% (peer average: ${String.format("%.1f", peerComparison.peerAverage)}%)"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Return on Capital Employed",
                value = inputs.roce,
                rationale = "ROCE: ${String.format("%.1f", inputs.roce)}% (capital efficiency metric)"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Operating Margin",
                value = inputs.operatingMargin,
                rationale = "Operating margin: ${String.format("%.1f", inputs.operatingMargin)}%"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Net Margin",
                value = inputs.netMargin,
                rationale = "Net margin: ${String.format("%.1f", inputs.netMargin)}%"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Margin Quality",
                value = calculateMarginQuality(inputs.operatingMargin, inputs.netMargin),
                rationale = "Net/Operating margin ratio: ${String.format("%.2f", calculateMarginQuality(inputs.operatingMargin, inputs.netMargin) / 100.0)}"
            )
        )
        
        return evidence
    }
}
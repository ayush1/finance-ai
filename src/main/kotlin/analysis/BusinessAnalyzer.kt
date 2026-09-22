package com.example.analysis

import com.example.model.domain.*
import java.util.concurrent.CompletableFuture

/**
 * Analyzes Business dimension: revenue scale, profitability, business quality
 */
class BusinessAnalyzer : DimensionAnalyzer<BusinessInputs>() {
    
    override fun analyze(
        inputs: BusinessInputs,
        peerData: List<Double>?
    ): CompletableFuture<DimensionAnalysis<BusinessInputs>> {
        return async {
            val derivedMetrics = mapOf(
                "revenue" to inputs.revenue,
                "operatingMargin" to inputs.operatingMargin,
                "netMargin" to inputs.netMargin,
                "segmentDiversity" to inputs.segmentDiversity.toDouble(),
                "marginQuality" to calculateMarginQuality(inputs.operatingMargin, inputs.netMargin)
            )
            
            // For business, use revenue as primary peer comparison metric
            val peerComparison = if (peerData != null && peerData.isNotEmpty()) {
                buildPeerComparison(inputs.revenue, peerData)
            } else {
                buildPeerComparison(inputs.revenue, listOf(inputs.revenue))
            }
            
            val evidence = buildEvidence(inputs, peerComparison)
            val trendSummary = TrendSummary(
                values = emptyList(),
                average = inputs.revenue,
                median = inputs.revenue,
                volatility = 0.0,
                trend = "Stable"
            )
            
            val assessment = buildAssessment(
                percentile = peerComparison.percentile,
                confidence = 0.8,
                summary = "Revenue scale: $${String.format("%.0f", inputs.revenue)}M. Operating margin: ${String.format("%.1f", inputs.operatingMargin)}%"
            )
            
            DimensionAnalysis(
                dimension = "Business",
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
            (netMargin / operatingMargin) * 100.0  // How much of operating income reaches net
        } else {
            0.0
        }
    }
    
    private fun buildEvidence(
        inputs: BusinessInputs,
        peerComparison: PeerComparison
    ): List<Evidence> {
        val evidence = mutableListOf<Evidence>()
        
        evidence.add(
            createEvidence(
                metric = "Revenue",
                value = inputs.revenue,
                benchmark = peerComparison.peerAverage,
                rationale = "Revenue: $${String.format("%.0f", inputs.revenue)}M (peer average: $${String.format("%.0f", peerComparison.peerAverage)}M)"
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
                rationale = "Net/Operating ratio: ${String.format("%.2f", calculateMarginQuality(inputs.operatingMargin, inputs.netMargin) / 100.0)}"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Segment Diversity",
                value = inputs.segmentDiversity.toDouble(),
                rationale = "Revenue streams: ${inputs.segmentDiversity} segments"
            )
        )
        
        return evidence
    }
}

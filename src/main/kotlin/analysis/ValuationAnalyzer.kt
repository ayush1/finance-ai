package com.example.analysis

import com.example.model.domain.*
import java.util.concurrent.CompletableFuture

/**
 * Analyzes Valuation dimension: PE, PB, PEG, dividend yield
 */
class ValuationAnalyzer : DimensionAnalyzer<ValuationInputs>() {
    
    override fun analyze(
        inputs: ValuationInputs,
        peerData: List<Double>?
    ): CompletableFuture<DimensionAnalysis<ValuationInputs>> {
        return async {
        val derivedMetrics = mutableMapOf(
            "pe" to inputs.pe,
            "pb" to inputs.pb
        )
        
        if (inputs.peg != null) {
            derivedMetrics["peg"] = inputs.peg
        }
        if (inputs.dividendYield != null) {
            derivedMetrics["dividendYield"] = inputs.dividendYield
        }
        if (inputs.priceToSales != null) {
            derivedMetrics["priceToSales"] = inputs.priceToSales
        }
        if (inputs.enterpriseValueToRevenue != null) {
            derivedMetrics["enterpriseValueToRevenue"] = inputs.enterpriseValueToRevenue
        }
        
        // Use PE ratio for peer comparison (lower can be better, but context matters)
        val peerComparison = if (peerData != null && peerData.isNotEmpty()) {
            buildPeerComparison(inputs.pe, peerData)
        } else {
            buildPeerComparison(inputs.pe, listOf(inputs.pe))
        }
        
        val evidence = buildEvidence(inputs, peerComparison)
        
        val trendSummary = TrendSummary(
            values = emptyList(),
            average = inputs.pe,
            median = inputs.pe,
            volatility = 0.0,
            trend = "Current"
        )
        
        val assessment = buildAssessment(
            percentile = peerComparison.percentile,
            confidence = 0.75,
            summary = "PE: ${String.format("%.1f", inputs.pe)}, PB: ${String.format("%.2f", inputs.pb)}"
        )
        
        DimensionAnalysis(
            dimension = "Valuation",
            rawInputs = inputs,
            derivedMetrics = derivedMetrics,
            historicalTrends = trendSummary,
            peerComparison = peerComparison,
            evidence = evidence,
            assessment = assessment
        )
        }
    }
    
    private fun buildEvidence(
        inputs: ValuationInputs,
        peerComparison: PeerComparison
    ): List<Evidence> {
        val evidence = mutableListOf<Evidence>()
        
        evidence.add(
            createEvidence(
                metric = "PE Ratio",
                value = inputs.pe,
                benchmark = peerComparison.peerAverage,
                rationale = "PE: ${String.format("%.1f", inputs.pe)} (peer average: ${String.format("%.1f", peerComparison.peerAverage)})"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Price-to-Book",
                value = inputs.pb,
                rationale = "P/B: ${String.format("%.2f", inputs.pb)}x"
            )
        )
        
        if (inputs.peg != null) {
            evidence.add(
                createEvidence(
                    metric = "PEG Ratio",
                    value = inputs.peg,
                    rationale = "PEG: ${String.format("%.2f", inputs.peg)} (PE/Growth rate)"
                )
            )
        }
        
        if (inputs.dividendYield != null) {
            evidence.add(
                createEvidence(
                    metric = "Dividend Yield",
                    value = inputs.dividendYield,
                    rationale = "Dividend yield: ${String.format("%.2f", inputs.dividendYield)}%"
                )
            )
        }
        
        if (inputs.priceToSales != null) {
            evidence.add(
                createEvidence(
                    metric = "Price-to-Sales",
                    value = inputs.priceToSales,
                    rationale = "P/S: ${String.format("%.2f", inputs.priceToSales)}x"
                )
            )
        }
        
        if (inputs.enterpriseValueToRevenue != null) {
            evidence.add(
                createEvidence(
                    metric = "EV/Revenue",
                    value = inputs.enterpriseValueToRevenue,
                    rationale = "EV/Revenue: ${String.format("%.2f", inputs.enterpriseValueToRevenue)}x"
                )
            )
        }
        
        return evidence
    }
}

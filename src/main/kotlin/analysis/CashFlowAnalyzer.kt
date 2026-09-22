package com.example.analysis

import com.example.model.domain.*
import java.util.concurrent.CompletableFuture

/**
 * Analyzes Cash Flow dimension: operating CF, free CF, cash quality
 */
class CashFlowAnalyzer : DimensionAnalyzer<CashFlowInputs>() {
    
    override fun analyze(
        inputs: CashFlowInputs,
        peerData: List<Double>?
    ): CompletableFuture<DimensionAnalysis<CashFlowInputs>> {
        return async {
        val derivedMetrics = mapOf(
            "operatingCashFlow" to inputs.operatingCashFlow,
            "freeCashFlow" to inputs.freeCashFlow,
            "cashConversionQuality" to inputs.ocfToNetIncome,  // OCF/NI ratio
            "capexIntensity" to calculateCapexIntensity(inputs),
            "fcfMargin" to calculateFcfMargin(inputs)
        )
        
        // Use free cash flow for peer comparison
        val peerComparison = if (peerData != null && peerData.isNotEmpty()) {
            buildPeerComparison(inputs.freeCashFlow, peerData)
        } else {
            buildPeerComparison(inputs.freeCashFlow, listOf(inputs.freeCashFlow))
        }
        
        val trendSummary = if (inputs.cashFlowHistory.isNotEmpty()) {
            buildTrendSummary(inputs.cashFlowHistory)
        } else {
            TrendSummary(
                values = emptyList(),
                average = inputs.operatingCashFlow,
                median = inputs.operatingCashFlow,
                volatility = 0.0,
                trend = "Insufficient Data"
            )
        }
        
        val evidence = buildEvidence(inputs, peerComparison)
        
        val assessment = buildAssessment(
            percentile = peerComparison.percentile,
            confidence = if (inputs.cashFlowHistory.size >= 3) 0.85 else 0.6,
            summary = "Operating CF: $${String.format("%.0f", inputs.operatingCashFlow)}M, Free CF: $${String.format("%.0f", inputs.freeCashFlow)}M"
        )
        
        DimensionAnalysis(
            dimension = "Cash Flow",
            rawInputs = inputs,
            derivedMetrics = derivedMetrics,
            historicalTrends = trendSummary,
            peerComparison = peerComparison,
            evidence = evidence,
            assessment = assessment
        )
        }
    }
    
    private fun calculateCapexIntensity(inputs: CashFlowInputs): Double {
        // CapEx as % of operating CF
        return if (inputs.operatingCashFlow > 0) {
            (inputs.capex / inputs.operatingCashFlow) * 100.0
        } else {
            0.0
        }
    }
    
    private fun calculateFcfMargin(inputs: CashFlowInputs): Double {
        // This would need revenue as input; for now return FCF
        return inputs.freeCashFlow
    }
    
    private fun buildEvidence(
        inputs: CashFlowInputs,
        peerComparison: PeerComparison
    ): List<Evidence> {
        val evidence = mutableListOf<Evidence>()
        
        evidence.add(
            createEvidence(
                metric = "Operating Cash Flow",
                value = inputs.operatingCashFlow,
                benchmark = peerComparison.peerAverage,
                rationale = "Operating CF: $${String.format("%.0f", inputs.operatingCashFlow)}M (peer average: $${String.format("%.0f", peerComparison.peerAverage)}M)"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Free Cash Flow",
                value = inputs.freeCashFlow,
                rationale = "Free CF: $${String.format("%.0f", inputs.freeCashFlow)}M (OCF - CapEx)"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "OCF to Net Income Ratio",
                value = inputs.ocfToNetIncome,
                rationale = "OCF/NI ratio: ${String.format("%.2f", inputs.ocfToNetIncome)} (earnings conversion quality)"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "CapEx Intensity",
                value = calculateCapexIntensity(inputs),
                rationale = "CapEx represents ${String.format("%.1f", calculateCapexIntensity(inputs))}% of operating CF"
            )
        )
        
        return evidence
    }
}

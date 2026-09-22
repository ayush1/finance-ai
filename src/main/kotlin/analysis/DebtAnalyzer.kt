package com.example.analysis

import com.example.model.domain.*
import java.util.concurrent.CompletableFuture

/**
 * Analyzes Debt dimension: leverage, solvency, interest coverage
 */
class DebtAnalyzer : DimensionAnalyzer<DebtInputs>() {
    
    override fun analyze(
        inputs: DebtInputs,
        peerData: List<Double>?
    ): CompletableFuture<DimensionAnalysis<DebtInputs>> {
        return async {
        val derivedMetrics = mapOf(
            "debtToEquity" to inputs.debtToEquity,
            "interestCoverage" to inputs.interestCoverage,
            "currentRatio" to inputs.currentRatio,
            "debtToAssets" to calculateDebtToAssets(inputs),
            "equityRatio" to calculateEquityRatio(inputs),
            "leverageRisk" to calculateLeverageRisk(inputs)
        )
        
        // Use D/E ratio for peer comparison (lower is better)
        val peerComparison = if (peerData != null && peerData.isNotEmpty()) {
            buildPeerComparison(inputs.debtToEquity, peerData)
        } else {
            buildPeerComparison(inputs.debtToEquity, listOf(inputs.debtToEquity))
        }
        
        val trendSummary = if (inputs.debtHistory.isNotEmpty()) {
            buildTrendSummary(inputs.debtHistory)
        } else {
            TrendSummary(
                values = emptyList(),
                average = inputs.debtToEquity,
                median = inputs.debtToEquity,
                volatility = 0.0,
                trend = "Insufficient Data"
            )
        }
        
        val evidence = buildEvidence(inputs, peerComparison)
        
        val assessment = buildAssessment(
            percentile = peerComparison.percentile,  // Lower debt is better, so keep as-is for AI to interpret
            confidence = 0.9,
            summary = "D/E: ${String.format("%.2f", inputs.debtToEquity)}, Interest Coverage: ${String.format("%.1f", inputs.interestCoverage)}x"
        )
        
        DimensionAnalysis(
            dimension = "Balance Sheet / Debt",
            rawInputs = inputs,
            derivedMetrics = derivedMetrics,
            historicalTrends = trendSummary,
            peerComparison = peerComparison,
            evidence = evidence,
            assessment = assessment
        )
        }
    }
    
    private fun calculateDebtToAssets(inputs: DebtInputs): Double {
        val totalAssets = inputs.totalDebt + inputs.equity
        return if (totalAssets > 0) {
            (inputs.totalDebt / totalAssets) * 100.0
        } else {
            0.0
        }
    }
    
    private fun calculateEquityRatio(inputs: DebtInputs): Double {
        val totalAssets = inputs.totalDebt + inputs.equity
        return if (totalAssets > 0) {
            (inputs.equity / totalAssets) * 100.0
        } else {
            0.0
        }
    }
    
    private fun calculateLeverageRisk(inputs: DebtInputs): Double {
        // Risk score based on multiple factors (0-100)
        var risk = 0.0
        
        // High D/E is risky
        risk += (inputs.debtToEquity / 2.0).coerceAtMost(40.0)
        
        // Low interest coverage is risky
        if (inputs.interestCoverage < 2.5) {
            risk += 30.0
        } else if (inputs.interestCoverage < 5.0) {
            risk += 15.0
        }
        
        // Low current ratio is risky
        if (inputs.currentRatio < 1.0) {
            risk += 20.0
        } else if (inputs.currentRatio < 1.5) {
            risk += 10.0
        }
        
        return risk.coerceIn(0.0, 100.0)
    }
    
    private fun buildEvidence(
        inputs: DebtInputs,
        peerComparison: PeerComparison
    ): List<Evidence> {
        val evidence = mutableListOf<Evidence>()
        
        evidence.add(
            createEvidence(
                metric = "Debt-to-Equity",
                value = inputs.debtToEquity,
                benchmark = peerComparison.peerAverage,
                rationale = "D/E ratio: ${String.format("%.2f", inputs.debtToEquity)} (peer average: ${String.format("%.2f", peerComparison.peerAverage)})"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Interest Coverage",
                value = inputs.interestCoverage,
                rationale = "Interest coverage ratio: ${String.format("%.1f", inputs.interestCoverage)}x (EBIT/Interest)"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Current Ratio",
                value = inputs.currentRatio,
                rationale = "Current ratio: ${String.format("%.2f", inputs.currentRatio)} (current assets/liabilities)"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Debt-to-Assets",
                value = calculateDebtToAssets(inputs),
                rationale = "Debt represents ${String.format("%.1f", calculateDebtToAssets(inputs))}% of total assets"
            )
        )
        
        return evidence
    }
}
package com.example.analysis

import com.example.model.domain.*
import java.util.concurrent.CompletableFuture

/**
 * Analyzes Ownership dimension: promoter holding, institutional ownership, control structure
 */
class OwnershipAnalyzer : DimensionAnalyzer<OwnershipInputs>() {
    
    override fun analyze(
        inputs: OwnershipInputs,
        peerData: List<Double>?
    ): CompletableFuture<DimensionAnalysis<OwnershipInputs>> {
        return async {
        val derivedMetrics = mutableMapOf(
            "promoterHolding" to inputs.promoterHolding,
            "promoterCommitment" to calculatePromotorCommitment(inputs),
            "ownershipConcentration" to inputs.promoterHolding  // How concentrated ownership is
        )
        
        if (inputs.institutionalHolding != null) {
            derivedMetrics["institutionalHolding"] = inputs.institutionalHolding
        }
        if (inputs.promoterPledged != null) {
            derivedMetrics["promoterPledged"] = inputs.promoterPledged
        }
        if (inputs.fiiHolding != null) {
            derivedMetrics["fiiHolding"] = inputs.fiiHolding
        }
        
        // Use promoter holding for peer comparison (context-dependent)
        val peerComparison = if (peerData != null && peerData.isNotEmpty()) {
            buildPeerComparison(inputs.promoterHolding, peerData)
        } else {
            buildPeerComparison(inputs.promoterHolding, listOf(inputs.promoterHolding))
        }
        
        val evidence = buildEvidence(inputs, peerComparison)
        
        val trendSummary = TrendSummary(
            values = emptyList(),
            average = inputs.promoterHolding,
            median = inputs.promoterHolding,
            volatility = 0.0,
            trend = "Current"
        )
        
        val assessment = buildAssessment(
            percentile = peerComparison.percentile,
            confidence = 0.8,
            summary = "Promoter holding: ${String.format("%.1f", inputs.promoterHolding)}%"
        )
        
        DimensionAnalysis(
            dimension = "Ownership",
            rawInputs = inputs,
            derivedMetrics = derivedMetrics,
            historicalTrends = trendSummary,
            peerComparison = peerComparison,
            evidence = evidence,
            assessment = assessment
        )
        }
    }
    
    private fun calculatePromotorCommitment(inputs: OwnershipInputs): Double {
        // Higher promoter holding = higher skin in the game
        // But pledged shares reduce this
        var commitment = inputs.promoterHolding
        
        if (inputs.promoterPledged != null && inputs.promoterPledged > 0) {
            // Pledged shares reduce confidence in commitment
            commitment -= (inputs.promoterPledged * 0.5)  // Heavy penalty for pledging
        }
        
        return commitment.coerceAtLeast(0.0)
    }
    
    private fun buildEvidence(
        inputs: OwnershipInputs,
        peerComparison: PeerComparison
    ): List<Evidence> {
        val evidence = mutableListOf<Evidence>()
        
        evidence.add(
            createEvidence(
                metric = "Promoter Holding",
                value = inputs.promoterHolding,
                rationale = "Promoter holding: ${String.format("%.1f", inputs.promoterHolding)}%"
            )
        )
        
        evidence.add(
            createEvidence(
                metric = "Promoter Commitment",
                value = calculatePromotorCommitment(inputs),
                rationale = "Adjusted commitment score (after pledging): ${String.format("%.1f", calculatePromotorCommitment(inputs))}%"
            )
        )
        
        if (inputs.institutionalHolding != null && inputs.institutionalHolding > 0) {
            evidence.add(
                createEvidence(
                    metric = "Institutional Holding",
                    value = inputs.institutionalHolding,
                    rationale = "Institutional holding: ${String.format("%.1f", inputs.institutionalHolding)}%"
                )
            )
        }
        
        if (inputs.promoterPledged != null && inputs.promoterPledged > 0) {
            val pledgeEvidence = Evidence(
                metric = "Pledged Shares",
                value = inputs.promoterPledged,
                benchmark = null,
                rating = "Neutral",
                rationale = "Promoter pledging: ${String.format("%.1f", inputs.promoterPledged)}% of promoter holding"
            )
            evidence.add(pledgeEvidence)
        }
        
        if (inputs.fiiHolding != null && inputs.fiiHolding > 0) {
            evidence.add(
                createEvidence(
                    metric = "FII Holding",
                    value = inputs.fiiHolding,
                    rationale = "Foreign institutional investor holding: ${String.format("%.1f", inputs.fiiHolding)}%"
                )
            )
        }
        
        if (inputs.promoterLockIn) {
            evidence.add(
                createEvidence(
                    metric = "Lock-in Period",
                    value = 1.0,
                    rationale = "Promoter shares are under lock-in"
                )
            )
        }
        
        return evidence
    }
}

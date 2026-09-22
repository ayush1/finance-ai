package com.example.ai

import com.example.model.CompanyIntelligence

class PromptBuilder {
    fun build(intel: CompanyIntelligence): String {
        val growthAnalysis = intel.growthAnalysis
        val profitabilityAnalysis = intel.profitabilityAnalysis
        val debtAnalysis = intel.debtAnalysis
        val cashFlowAnalysis = intel.cashFlowAnalysis
        val valuationAnalysis = intel.valuationAnalysis
        val ownershipAnalysis = intel.ownershipAnalysis

        val revenueHistory = growthAnalysis.rawInputs.revenueHistory.let {
            if (it.isNotEmpty()) it.joinToString(" → ") else "N/A"
        }

        val evidenceSection = listOf(
            growthAnalysis.evidence,
            profitabilityAnalysis.evidence,
            debtAnalysis.evidence
        ).flatten().takeIf { it.isNotEmpty() }?.let { evidenceList ->
            "EVIDENCE\n|" + evidenceList.joinToString("\n|") {
                "${it.metric}: ${it.value} (${it.rating})"
            }
        } ?: ""

        val cashFlowInputs = cashFlowAnalysis.rawInputs
        val valuationInputs = valuationAnalysis.rawInputs
        val ownershipInputs = ownershipAnalysis.rawInputs

        return """
            ${intel.companyName} | ${intel.symbol} | ${intel.industry}
            Rev ₹${String.format("%.0f", growthAnalysis.rawInputs.revenueHistory.lastOrNull() ?: 0.0)}M

            Growth: YoY ${String.format("%.1f", growthAnalysis.rawInputs.revenueGrowth)}%, CAGR ${String.format("%.1f", growthAnalysis.historicalTrends.cagr ?: 0.0)}%, vol ${String.format("%.1f", growthAnalysis.historicalTrends.volatility)}%, Trend ${growthAnalysis.historicalTrends.trend}
            Profit: ROE ${String.format("%.1f", profitabilityAnalysis.rawInputs.roe)}%, ROCE ${String.format("%.1f", profitabilityAnalysis.rawInputs.roce)}%, OpM ${String.format("%.1f", profitabilityAnalysis.rawInputs.operatingMargin)}%, NetM ${String.format("%.1f", profitabilityAnalysis.rawInputs.netMargin)}%
            Cash: OCF ₹${String.format("%.0f", cashFlowInputs.operatingCashFlow)}M, FCF ₹${String.format("%.0f", cashFlowInputs.freeCashFlow)}M, OCF/NI ${String.format("%.1f", cashFlowInputs.ocfToNetIncome)}x, FCF ${if (cashFlowInputs.freeCashFlow > 0) "up" else "down"}
            Debt: D/E  ${String.format("%.2f", debtAnalysis.rawInputs.debtToEquity)}, IntCov ${String.format("%.1f", debtAnalysis.rawInputs.interestCoverage)}x, CurrRatio ${String.format("%.1f", debtAnalysis.rawInputs.currentRatio)}
            Val: PE ${String.format("%.1f", valuationInputs.pe)}x, PB ${String.format("%.1f", valuationInputs.pb)}x, PEG ${String.format("%.1f", valuationInputs.peg ?: 0.0)}, EV/Revenue ${String.format("%.1f", valuationInputs.enterpriseValueToRevenue ?: 0.0)}x
            Own: Prom ${String.format("%.0f", ownershipInputs.promoterHolding)}%, pledge ${String.format("%.0f", ownershipInputs.promoterPledged ?: 0.0)}%, FII ${String.format("%.0f", ownershipInputs.fiiHolding ?: 0.0)}%, DII ${String.format("%.0f", (ownershipInputs.institutionalHolding ?: 0.0) - (ownershipInputs.fiiHolding ?: 0.0))}%
            Peers (company/median): OpM ${String.format("%.0f", profitabilityAnalysis.rawInputs.operatingMargin)}/${String.format("%.0f", profitabilityAnalysis.peerComparison.medianMetric)}%, ROE ${String.format("%.0f", profitabilityAnalysis.rawInputs.roe)}/${String.format("%.0f", profitabilityAnalysis.peerComparison.medianMetric)}%, D/E  (${String.format("%.0f", debtAnalysis.peerComparison.percentile)}th percentile)

            Explain simply for beginners. Use only supplied facts; no invented facts or investment advice. Explain terms as needed. Return JSON only:
            {"summary":"100-150 words","strengths":["...","..."],"risks":["...","..."],"thingsToWatch":["...","..."]}
        """.trimMargin()



    }
}
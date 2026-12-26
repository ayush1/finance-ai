package com.example.ai

import com.example.model.CompanyIntelligence
import java.util.Locale

class PromptBuilder {
    companion object {
        /** Bump when the prompt changes so stored explanations are regenerated. */
        const val VERSION = "1"
    }

    fun build(intel: CompanyIntelligence): String {
        val growth = intel.growthAnalysis
        val profit = intel.profitabilityAnalysis
        val debt = intel.debtAnalysis
        val cash = intel.cashFlowAnalysis.rawInputs
        val valuation = intel.valuationAnalysis.rawInputs
        val own = intel.ownershipAnalysis.rawInputs

        val g = growth.rawInputs
        val trends = growth.historicalTrends
        val p = profit.rawInputs
        val d = debt.rawInputs

        return """
            ${intel.companyName} | ${intel.symbol} | ${intel.industry}
            Rev ₹${f(g.revenueHistory.lastOrNull() ?: 0.0, 0)}M
            Growth: YoY ${f(g.revenueGrowth)}%, CAGR ${f(trends.cagr ?: 0.0)}%, vol ${f(trends.volatility)}, Trend ${trends.trend}
            Profit: ROE ${f(p.roe)}%, ROCE ${f(p.roce)}%, OpM ${f(p.operatingMargin)}%, NetM ${f(p.netMargin)}%
            Cash: OCF ₹${f(cash.operatingCashFlow, 0)}M, FCF ₹${f(cash.freeCashFlow, 0)}M (${if (cash.freeCashFlow > 0) "positive" else "negative"}), OCF/NI ${f(cash.ocfToNetIncome)}x
            Debt: D/E ${f(d.debtToEquity, 2)}, IntCov ${f(d.interestCoverage)}x, CurrRatio ${f(d.currentRatio)}
            Val: PE ${f(valuation.pe)}x, PB ${f(valuation.pb)}x, PEG ${f(valuation.peg ?: 0.0)}, EV/Rev ${f(valuation.enterpriseValueToRevenue ?: 0.0)}x
            Own: Prom ${f(own.promoterHolding, 0)}%, pledged ${f(own.promoterPledged ?: 0.0, 0)}%, FII ${f(own.fiiHolding ?: 0.0, 0)}%, DII ${f((own.institutionalHolding ?: 0.0) - (own.fiiHolding ?: 0.0), 0)}%
            Peers: ROE ${f(p.roe, 0)}% vs peer median ${f(profit.peerComparison.peerMedian, 0)}%; D/E is higher than ${f(debt.peerComparison.percentile, 0)}% of peers

            Explain for a complete beginner in plain everyday words; avoid finance jargon, or explain any term in a few words. Use only the facts above; invent no numbers or facts; give no buy/sell/hold advice. Return JSON only:
            {"summary":"100-150 words","strengths":["...","..."],"risks":["...","..."],"thingsToWatch":["...","..."]}
        """.trimIndent()
    }

    private fun f(value: Double, decimals: Int = 1) = String.format(Locale.ROOT, "%.${decimals}f", value)
}

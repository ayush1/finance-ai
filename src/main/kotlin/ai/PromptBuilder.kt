package com.example.ai

import com.example.model.CompanyIntelligence
import java.util.Locale

class PromptBuilder {
    companion object {
        /** Bump when the prompt changes so stored explanations are regenerated. */
        const val VERSION = "2"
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

        val facts = listOf(
            "${intel.companyName} | ${intel.symbol} | ${intel.industry}",
            "Growth: revenue YoY ${f(g.revenueGrowth)}%" +
                opt(trends.cagr, ", CAGR ") { "${f(it)}%" } + ", trend ${trends.trend}" +
                opt(g.earningsGrowth, ", earnings growth ") { "${f(it)}%" },
            "Profit: ROE ${f(p.roe)}%, ROCE ${f(p.roce)}%, operating margin ${f(p.operatingMargin)}%, net margin ${f(p.netMargin)}%",
            "Cash: free cash flow ${if (cash.freeCashFlow > 0) "positive" else "negative"}, " +
                "operating cash flow is ${f(cash.ocfToNetIncome)}x net profit",
            "Debt: debt/equity ${f(d.debtToEquity, 2)}, interest cover ${f(d.interestCoverage)}x, current ratio ${f(d.currentRatio)}",
            "Valuation: P/E ${f(valuation.pe)}x, P/B ${f(valuation.pb)}x" +
                opt(valuation.peg, ", PEG ") { f(it) } +
                opt(valuation.dividendYield, ", dividend yield ") { "${f(it)}%" },
            "Ownership: promoters ${f(own.promoterHolding, 0)}%" +
                opt(own.promoterPledged, ", promoter shares pledged ") { "${f(it, 0)}%" } +
                opt(own.fiiHolding, ", foreign investors ") { "${f(it, 0)}%" },
            "Peer medians: revenue growth ${f(growth.peerComparison.peerMedian)}%, ROE ${f(profit.peerComparison.peerMedian)}%, " +
                "debt/equity ${f(debt.peerComparison.peerMedian, 2)}"
        ).joinToString("\n")

        return """
            $facts

            Write for a complete beginner, in plain everyday words; explain any finance term in a few words.
            Rules:
            - Use only the facts above. Invent nothing. Give no buy/sell/hold advice.
            - Quote the actual figures above (percentages and ratios) so each point is concrete. Never write money amounts (no currency symbols, million, billion, crore).
            - Start the summary with the main takeaway, not with "X is a company that...". Cover growth, profitability, debt and valuation, and compare with the peer medians where useful.
            - strengths and risks: 2-4 items each, every item tied to a specific figure. List a risk only if the facts support it; never invent one to fill space.
            - thingsToWatch: 2-3 concrete, forward-looking items.
            Return JSON only:
            {"summary":"100-150 words","strengths":["..."],"risks":["..."],"thingsToWatch":["..."]}
        """.trimIndent()
    }

    private fun <T : Any> opt(value: T?, label: String, render: (T) -> String) =
        value?.let { label + render(it) } ?: ""

    private fun f(value: Double, decimals: Int = 1) = String.format(Locale.ROOT, "%.${decimals}f", value)
}

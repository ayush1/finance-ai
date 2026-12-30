package com.example.ai

import com.example.model.CompanyIntelligence
import com.example.model.PeerSummary
import java.util.Locale

class PromptBuilder {
    companion object {
        /** Bump when the prompt changes so stored explanations are regenerated. */
        const val VERSION = "4"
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
            "Sales: grew ${f(g.revenueGrowth)}% over the last 12 months versus the 12 months before" +
                opt(trends.cagr, ", and about ") { "${f(it)}% a year over the past few years" } +
                ", overall direction ${trends.trend}" +
                opt(g.earningsGrowth, "; profit changed by ") { "${f(it)}%" },
            "Profit: for every 100 of sales it keeps about ${f(p.netMargin)} as profit; " +
                "for every 100 that shareholders have put in it earns about ${f(p.roe)} a year; " +
                "the core business keeps about ${f(p.operatingMargin)} of every 100 of sales before interest and tax",
            "Cash: free cash after spending on equipment is ${if (cash.freeCashFlow > 0) "positive" else "negative"}" +
                (if (cash.ocfToNetIncome > 0) "; cash from running the business is ${f(cash.ocfToNetIncome)} times its profit" else ""),
            "Debt: owes ${f(d.debtToEquity, 2)} for every 1 of shareholders' money; " +
                "earns ${f(d.interestCoverage)} times what it needs to pay yearly interest; " +
                "has ${f(d.currentRatio, 2)} of short-term assets for every 1 of bills due within a year",
            "Share price: ${f(valuation.pe)} times one year of profit; ${f(valuation.pb)} times the value of what the company owns after debts" +
                opt(valuation.dividendYield, "; yearly dividend is ") { "${f(it)}% of the share price" },
            "Owners: founders/promoters hold ${f(own.promoterHolding, 0)}%" +
                opt(own.promoterPledged, ", of which ") { "${f(it, 0)}% is pledged to lenders" } +
                opt(own.fiiHolding, "; foreign investors hold ") { "${f(it, 0)}%" },
            similarCompanies(intel.peerSummary)
        ).filter { it.isNotEmpty() }.joinToString("\n")

        return """
            $facts

            Explain this company to a friend who has never studied finance or investing. Use short sentences and everyday words.
            Rules:
            - Use only the facts above. Invent nothing. Give no buy/sell/hold advice.
            - Never use finance jargon or abbreviations: no ROE, ROCE, P/E, P/B, PEG, CAGR, EBITDA, margin, debt-to-equity, interest cover, free cash flow, current ratio, valuation, year-over-year, peer median, ratio, multiple. Say it in plain words instead, e.g. "for every 100 it sells, it keeps about 8 as profit" or "it owes less than it owns".
            - Use a few key numbers (at most 6 in the summary), rounded to whole numbers where possible, always with a plain explanation of what the number means. Never write money amounts (no currency symbols, million, billion, crore).
            - Call peers "similar companies". Start the summary with the main takeaway, not with "X is a company that...". Cover growth, profit, debt and whether the share price looks high or low.
            - strengths and risks: 2-4 items each, one short plain sentence per item, tied to a specific number. List a risk only if the facts support it; never invent one to fill space.
            - thingsToWatch: 2-3 concrete, forward-looking items in plain words.
            Return JSON only:
            {"summary":"80-120 words","strengths":["..."],"risks":["..."],"thingsToWatch":["..."]}
        """.trimIndent()
    }

    private fun similarCompanies(peers: PeerSummary): String {
        if (peers.isEmpty) return ""
        val parts = listOfNotNull(
            peers.netMargin?.let { "for every 100 of sales they keep about ${f(it)} as profit" },
            peers.roe?.let { "for every 100 that shareholders have put in they earn about ${f(it)} a year" },
            peers.pe?.let { "their share prices are about ${f(it)} times one year of profit" }
        )
        return "Typical similar company: " + parts.joinToString("; ")
    }

    private fun <T : Any> opt(value: T?, label: String, render: (T) -> String) =
        value?.let { label + render(it) } ?: ""

    private fun f(value: Double, decimals: Int = 1) = String.format(Locale.ROOT, "%.${decimals}f", value)
}

package com.example.analysis

import com.example.model.CompanyFinancialData
import com.example.model.CompanyIntelligence
import com.example.model.PeerSummary
import java.util.concurrent.CompletableFuture

/**
 * Orchestrates analysis across all 7 financial dimensions in parallel
 * All analyzers run asynchronously and results are composed
 */
class FinancialAnalyzer(
    private val businessAnalyzer: BusinessAnalyzer = BusinessAnalyzer(),
    private val growthAnalyzer: GrowthAnalyzer = GrowthAnalyzer(),
    private val profitabilityAnalyzer: ProfitabilityAnalyzer = ProfitabilityAnalyzer(),
    private val cashFlowAnalyzer: CashFlowAnalyzer = CashFlowAnalyzer(),
    private val debtAnalyzer: DebtAnalyzer = DebtAnalyzer(),
    private val valuationAnalyzer: ValuationAnalyzer = ValuationAnalyzer(),
    private val ownershipAnalyzer: OwnershipAnalyzer = OwnershipAnalyzer()
) {
    
    /**
     * Analyze company financials asynchronously
     * All 7 dimensions analyzed in parallel
     */
    fun analyze(financialData: CompanyFinancialData): CompletableFuture<CompanyIntelligence> {
        // The stock data API only supplies peer ROE, net margin and P/E, so other dimensions are compared without peers.
        val peers = financialData.peers
        val businessFuture = businessAnalyzer.analyze(financialData.business, null)
        val growthFuture = growthAnalyzer.analyze(financialData.growth, null)
        val profitabilityFuture = profitabilityAnalyzer.analyze(financialData.profitability, peers.roe.enoughPeers())
        val cashFlowFuture = cashFlowAnalyzer.analyze(financialData.cashFlow, null)
        val debtFuture = debtAnalyzer.analyze(financialData.debt, null)
        val valuationFuture = valuationAnalyzer.analyze(financialData.valuation, peers.pe.enoughPeers())
        val ownershipFuture = ownershipAnalyzer.analyze(financialData.ownership, null)

        // Compose all results
        return CompletableFuture.allOf(
            businessFuture, growthFuture, profitabilityFuture, cashFlowFuture,
            debtFuture, valuationFuture, ownershipFuture
        ).thenApply {
            val businessAnalysis = businessFuture.join()
            val growthAnalysis = growthFuture.join()
            val profitabilityAnalysis = profitabilityFuture.join()
            val cashFlowAnalysis = cashFlowFuture.join()
            val debtAnalysis = debtFuture.join()
            val valuationAnalysis = valuationFuture.join()
            val ownershipAnalysis = ownershipFuture.join()
            
            val notes = buildNotes(financialData)
            
            CompanyIntelligence(
                symbol = financialData.symbol,
                companyName = financialData.companyName,
                industry = financialData.industry,
                businessAnalysis = businessAnalysis,
                growthAnalysis = growthAnalysis,
                profitabilityAnalysis = profitabilityAnalysis,
                cashFlowAnalysis = cashFlowAnalysis,
                debtAnalysis = debtAnalysis,
                valuationAnalysis = valuationAnalysis,
                ownershipAnalysis = ownershipAnalysis,
                peerSummary = PeerSummary(
                    roe = peers.roe.enoughPeers()?.median(),
                    netMargin = peers.netMargin.enoughPeers()?.median(),
                    pe = peers.pe.enoughPeers()?.median()
                ),
                notes = notes
            )
        }
    }
    
    private fun List<Double>.enoughPeers(): List<Double>? = takeIf { it.size >= MIN_PEERS }

    private fun List<Double>.median(): Double {
        val sorted = sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2.0 else sorted[mid]
    }

    private fun buildNotes(data: CompanyFinancialData): List<String> {
        val notes = mutableListOf<String>()
        
        // Report facts only - no interpretation
        if (data.cashFlow.freeCashFlow < 0) {
            notes.add("Free Cash Flow: $${String.format("%.0f", data.cashFlow.freeCashFlow)}M")
        }
        
        if (data.ownership.promoterPledged != null && data.ownership.promoterPledged > 0) {
            notes.add("Promoter pledging: ${String.format("%.1f", data.ownership.promoterPledged)}%")
        }
        
        if (data.valuation.pe > 0) {
            notes.add("PE ratio: ${String.format("%.1f", data.valuation.pe)}")
        }
        
        if (data.debt.interestCoverage > 0) {
            notes.add("Interest coverage: ${String.format("%.1f", data.debt.interestCoverage)}x")
        }
        
        return notes
    }

    private companion object {
        const val MIN_PEERS = 3
    }
}

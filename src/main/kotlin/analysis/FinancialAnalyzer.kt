package com.example.analysis

import com.example.model.CompanyFinancialData
import com.example.model.CompanyIntelligence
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
    private val ownershipAnalyzer: OwnershipAnalyzer = OwnershipAnalyzer(),
    private val peerBenchmarkingService: PeerBenchmarkingService = PeerBenchmarkingService()
) {
    
    /**
     * Analyze company financials asynchronously
     * All 7 dimensions analyzed in parallel
     */
    fun analyze(financialData: CompanyFinancialData): CompletableFuture<CompanyIntelligence> {
        // Run all 7 analyzers in parallel
        // Fetch mock peer data for each primary metric so analyzers can perform peer comparisons
        val revenuePeers = peerBenchmarkingService.fetchPeerValues("revenue", financialData.industry, financialData.business.revenue)
        val growthPeers = peerBenchmarkingService.fetchPeerValues("revenueGrowth", financialData.industry, financialData.growth.revenueGrowth)
        val profitabilityPeers = peerBenchmarkingService.fetchPeerValues("roe", financialData.industry, financialData.profitability.roe)
        val debtPeers = peerBenchmarkingService.fetchPeerValues("debtToEquity", financialData.industry, financialData.debt.debtToEquity)
        val cashFlowPeers = peerBenchmarkingService.fetchPeerValues("cashFlow", financialData.industry, financialData.cashFlow.freeCashFlow)
        val valuationPeers = peerBenchmarkingService.fetchPeerValues("pe", financialData.industry, financialData.valuation.pe)
        val ownershipPeers = peerBenchmarkingService.fetchPeerValues("promoterHolding", financialData.industry, financialData.ownership.promoterHolding)

        val businessFuture = businessAnalyzer.analyze(financialData.business, revenuePeers)
        val growthFuture = growthAnalyzer.analyze(financialData.growth, growthPeers)
        val profitabilityFuture = profitabilityAnalyzer.analyze(financialData.profitability, profitabilityPeers)
        val cashFlowFuture = cashFlowAnalyzer.analyze(financialData.cashFlow, cashFlowPeers)
        val debtFuture = debtAnalyzer.analyze(financialData.debt, debtPeers)
        val valuationFuture = valuationAnalyzer.analyze(financialData.valuation, valuationPeers)
        val ownershipFuture = ownershipAnalyzer.analyze(financialData.ownership, ownershipPeers)
        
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
                notes = notes
            )
        }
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
}
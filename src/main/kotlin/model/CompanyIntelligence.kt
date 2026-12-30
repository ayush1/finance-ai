package com.example.model

import com.example.model.domain.DimensionAnalysis
import com.example.model.domain.*

/**
 * Intelligent view of company's financial health
 * Composed of 7 dimension analyses with peer-benchmarked assessments
 */
data class CompanyIntelligence(
    val symbol: String,
    val companyName: String,
    val industry: String,
    val analysisDate: Long = System.currentTimeMillis(),
    
    // 7 Dimensions with full analysis
    val businessAnalysis: DimensionAnalysis<BusinessInputs>,
    val growthAnalysis: DimensionAnalysis<GrowthInputs>,
    val profitabilityAnalysis: DimensionAnalysis<ProfitabilityInputs>,
    val cashFlowAnalysis: DimensionAnalysis<CashFlowInputs>,
    val debtAnalysis: DimensionAnalysis<DebtInputs>,
    val valuationAnalysis: DimensionAnalysis<ValuationInputs>,
    val ownershipAnalysis: DimensionAnalysis<OwnershipInputs>,
    
    val peerSummary: PeerSummary = PeerSummary(),
    val notes: List<String> = emptyList(),        // General observations
)
package com.example.model

data class CompanyFinancialData(
    val symbol: String,
    val companyName: String,
    val revenueGrowth: Double,
    val roe: Double,
    val roce: Double,
    val debtToEquity: Double,
    val cashFlowPositive: Boolean,
    val operatingMargin: Double,
    val promoterHolding: Double,
    val pe: Double
)
package com.example.provider

import com.example.model.CompanyFinancialData

interface FinancialDataProvider {

    /** Returns null when the symbol is unknown. */
    suspend fun getCompany(symbol: String): CompanyFinancialData?

    /** Symbols the refresh job keeps up to date. */
    fun symbols(): List<String>

}

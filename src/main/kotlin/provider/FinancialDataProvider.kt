package com.example.provider

import com.example.model.CompanyFinancialData

interface FinancialDataProvider {

    fun getCompany(symbol : String): CompanyFinancialData

}
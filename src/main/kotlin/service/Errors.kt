package com.example.service

class SymbolNotFoundException(symbol: String) : RuntimeException("No data available for symbol '$symbol'")

class AiGenerationException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class FinancialDataException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

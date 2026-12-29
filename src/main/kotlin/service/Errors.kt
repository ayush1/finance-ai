package com.example.service

class SymbolNotFoundException(symbol: String) : RuntimeException("No data available for symbol '$symbol'")

open class AiGenerationException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class AiBudgetExceededException(limit: Long) :
    AiGenerationException("Daily AI token budget of $limit exhausted")

class FinancialDataException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

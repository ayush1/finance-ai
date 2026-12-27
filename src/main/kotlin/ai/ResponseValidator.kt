package com.example.ai

import com.example.model.AiResponse

class ResponseValidator {
    private companion object {
        const val MAX_SUMMARY_LENGTH = 1100
        val BUY_SELL_KEYWORDS = setOf("buy", "sell", "hold", "bullish", "bearish", "long", "short")
        val JARGON_REGEX = Regex("""\b(ROE|ROCE|P/E|P/B|PEG|CAGR|EBITDA|debt-to-equity|interest cover(?:age)?|free cash flow|year-over-year|peer medians?)\b""", RegexOption.IGNORE_CASE)
        val INVENTED_NUMBER_REGEX = Regex("""(?<!\d)\d+(?:\.\d+)?%?\s*(?:billion|million|thousand|M|B|K|dollars?|rupees?|INR|USD)\b""", RegexOption.IGNORE_CASE)
    }
    
    fun validate(response: AiResponse): ValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        
        errors.addAll(validateRequiredFields(response))
        warnings.addAll(validateNoBuySellRecommendations(response)) // downgraded to warning
        warnings.addAll(validateNoJargon(response))
        errors.addAll(validateSummaryLength(response))
        errors.addAll(validateNoInventedNumbers(response))
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors,
            warnings = warnings
        )
    }
    
    private fun validateRequiredFields(response: AiResponse): List<String> {
        val errors = mutableListOf<String>()
        
        if (response.summary.isBlank()) {
            errors.add("Summary field is required and cannot be empty")
        }
        if (response.strengths.isEmpty()) {
            errors.add("Strengths list is required and must contain at least one item")
        }
        if (response.risks.isEmpty()) {
            errors.add("Risks list is required and must contain at least one item")
        }
        if (response.thingsToWatch.isEmpty()) {
            errors.add("ThingsToWatch list is required and must contain at least one item")
        }
        
        return errors
    }
    
    /**
     * Check for buy/sell words but return them as warnings only.
     * The LLM prompt should be responsible for preventing these words.
     */
    private fun validateNoBuySellRecommendations(response: AiResponse): List<String> {
        val warnings = mutableListOf<String>()
        val combinedText = (
            response.summary + " " +
            response.strengths.joinToString(" ") + " " +
            response.risks.joinToString(" ") + " " +
            response.thingsToWatch.joinToString(" ")
        ).lowercase()
        
        val foundKeywords = BUY_SELL_KEYWORDS.filter { Regex("\\b$it\\b").containsMatchIn(combinedText) }
        if (foundKeywords.isNotEmpty()) {
            warnings.add("Response contains restricted words: ${foundKeywords.joinToString(", ")}")
        }
        
        return warnings
    }
    
    private fun validateNoJargon(response: AiResponse): List<String> {
        val text = listOf(response.summary) + response.strengths + response.risks + response.thingsToWatch
        val found = JARGON_REGEX.findAll(text.joinToString(" ")).map { it.value.lowercase() }.toSet()
        return if (found.isEmpty()) emptyList() else listOf("Response uses finance jargon: ${found.joinToString(", ")}")
    }

    private fun validateSummaryLength(response: AiResponse): List<String> {
        val errors = mutableListOf<String>()
        
        if (response.summary.length > MAX_SUMMARY_LENGTH) {
            errors.add("Summary exceeds maximum length of $MAX_SUMMARY_LENGTH characters (current: ${response.summary.length})")
        }
        
        return errors
    }
    
    private fun validateNoInventedNumbers(response: AiResponse): List<String> {
        val errors = mutableListOf<String>()
        val combinedText = (
            response.summary + " " +
            response.strengths.joinToString(" ") + " " +
            response.risks.joinToString(" ") + " " +
            response.thingsToWatch.joinToString(" ")
        )
        
        val inventedNumbers = INVENTED_NUMBER_REGEX.findAll(combinedText).map { it.value }.toList()
        if (inventedNumbers.isNotEmpty()) {
            errors.add("Response contains potentially invented financial numbers: ${inventedNumbers.joinToString(", ")}")
        }
        
        return errors
    }
    
    data class ValidationResult(
        val isValid: Boolean,
        val errors: List<String>,
        val warnings: List<String> = emptyList()
    ) {
        fun throwIfInvalid() {
            if (!isValid) {
                throw IllegalArgumentException("Validation failed:\n${errors.joinToString("\n")}")
            }
        }
    }
}
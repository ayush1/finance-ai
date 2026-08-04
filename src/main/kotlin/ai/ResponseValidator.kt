package com.example.ai

import com.example.model.AiResponse

class ResponseValidator {
    private companion object {
        const val MAX_SUMMARY_LENGTH = 500
        val BUY_SELL_KEYWORDS = setOf("buy", "sell", "hold", "bullish", "bearish", "long", "short")
        val INVENTED_NUMBER_REGEX = Regex("""(?<!\d)\d+(?:\.\d+)?%?\s*(?:billion|million|thousand|M|B|K|dollars?|rupees?|INR|USD)""", RegexOption.IGNORE_CASE)
    }
    
    fun validate(response: AiResponse): ValidationResult {
        val errors = mutableListOf<String>()
        
        errors.addAll(validateRequiredFields(response))
        errors.addAll(validateNoBuySellRecommendations(response))
        errors.addAll(validateSummaryLength(response))
        errors.addAll(validateNoInventedNumbers(response))
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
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
    
    private fun validateNoBuySellRecommendations(response: AiResponse): List<String> {
        val errors = mutableListOf<String>()
        val combinedText = (
            response.summary + " " +
            response.strengths.joinToString(" ") + " " +
            response.risks.joinToString(" ") + " " +
            response.thingsToWatch.joinToString(" ")
        ).lowercase()
        
        val foundKeywords = BUY_SELL_KEYWORDS.filter { combinedText.contains(it) }
        if (foundKeywords.isNotEmpty()) {
            errors.add("Response contains investment recommendations: ${foundKeywords.joinToString(", ")}")
        }
        
        return errors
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
        val errors: List<String>
    ) {
        fun throwIfInvalid() {
            if (!isValid) {
                throw IllegalArgumentException("Validation failed:\n${errors.joinToString("\n")}")
            }
        }
    }
}
package com.example

import com.example.ai.ResponseValidator
import com.example.model.AiResponse
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResponseValidatorTest {
    private val validator = ResponseValidator()

    private fun response(summary: String) =
        AiResponse(summary, listOf("a"), listOf("b"), listOf("c"))

    @Test
    fun `plain words after a number are not flagged as invented figures`() {
        assertTrue(validator.validate(response("Profit rose for 5 more years and 3 big clients stayed.")).isValid)
    }

    @Test
    fun `money amounts are flagged as invented figures`() {
        assertFalse(validator.validate(response("It earned 500 million last year.")).isValid)
    }

    @Test
    fun `150 word summary fits the length limit`() {
        assertTrue(validator.validate(response(List(150) { "word" }.joinToString(" "))).isValid)
    }

    @Test
    fun `substring matches do not trigger buy-sell warnings`() {
        assertTrue(validator.validate(response("Strong household brand along with steady sales.")).warnings.isEmpty())
    }
}

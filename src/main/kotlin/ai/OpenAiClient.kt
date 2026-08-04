package com.example.ai

import com.example.model.AiResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

class OpenAiClient {
    fun generate(prompt: String): AiResponse {
        // Mock JSON response
        val mockResponse = """
        {
            "summary": "Financial Health: The company demonstrates solid financial performance with strong revenue growth and healthy profitability margins.",
            "strengths": ["Consistent revenue generation", "Manageable debt levels", "Positive net income"],
            "risks": ["Market volatility concerns", "Sector headwinds"],
            "thingsToWatch": ["Interest rate changes", "Competitive landscape"]
        }
        """.trimIndent()
        
        val jsonObject = Json.parseToJsonElement(mockResponse).jsonObject
        return AiResponse(
            summary = jsonObject["summary"]?.jsonPrimitive?.content ?: "",
            strengths = jsonObject["strengths"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(),
            risks = jsonObject["risks"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(),
            thingsToWatch = jsonObject["thingsToWatch"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
        )
    }
}
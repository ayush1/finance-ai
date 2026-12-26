package com.example.ai

import com.example.model.AiResponse

class MockAiClient : AiClient {
    override val name = "mock"

    override suspend fun generate(prompt: String) = AiResponse(
        summary = "Mock response: set OPENAI_API_KEY to get a real explanation for this company.",
        strengths = listOf("Mock strength"),
        risks = listOf("Mock risk"),
        thingsToWatch = listOf("Mock item")
    )
}

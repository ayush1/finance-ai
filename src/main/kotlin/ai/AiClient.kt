package com.example.ai

import com.example.model.AiResponse

interface AiClient {
    val name: String
    suspend fun generate(prompt: String): AiResponse
}

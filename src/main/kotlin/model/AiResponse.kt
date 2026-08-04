package com.example.model

data class AiResponse (
    val summary: String = "",
    val strengths: List<String> = listOf(),
    val risks: List<String> = listOf(),
    val thingsToWatch: List<String> = listOf()
)
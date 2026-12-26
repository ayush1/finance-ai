package com.example.model

import kotlinx.serialization.Serializable

@Serializable
data class CompanyExplanation(
    val symbol: String,
    val company: String,
    val explanation: String,
    val strengths: List<String> = emptyList(),
    val risks: List<String> = emptyList(),
    val thingsToWatch: List<String> = emptyList(),
    val disclaimer: String = DISCLAIMER
) {
    companion object {
        const val DISCLAIMER = "For education only. This is not investment advice."
    }
}

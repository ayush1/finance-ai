package com.example.service

import com.example.model.CompanyExplanation

/** Durable store for generated explanations; every hit is one LLM call saved. */
interface ExplanationStore {
    /** Newest stored explanation for this key generated at or after [notBefore] (epoch millis), or null. */
    suspend fun find(symbol: String, promptVersion: String, model: String, notBefore: Long): CompanyExplanation?

    /** Prompt hash of the stored explanation regardless of age, or null if none. */
    suspend fun findDataHash(symbol: String, promptVersion: String, model: String): String?

    /** Marks the stored explanation as freshly verified so the TTL restarts. */
    suspend fun touch(symbol: String, promptVersion: String, model: String)

    suspend fun save(symbol: String, promptVersion: String, model: String, dataHash: String, explanation: CompanyExplanation)
}

object NoOpExplanationStore : ExplanationStore {
    override suspend fun find(symbol: String, promptVersion: String, model: String, notBefore: Long): CompanyExplanation? = null
    override suspend fun findDataHash(symbol: String, promptVersion: String, model: String): String? = null
    override suspend fun touch(symbol: String, promptVersion: String, model: String) = Unit
    override suspend fun save(symbol: String, promptVersion: String, model: String, dataHash: String, explanation: CompanyExplanation) = Unit
}

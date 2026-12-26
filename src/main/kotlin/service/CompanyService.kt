package com.example.service

import com.example.ai.AiClient
import com.example.ai.PromptBuilder
import com.example.ai.ResponseValidator
import com.example.analysis.FinancialAnalyzer
import com.example.model.CompanyExplanation
import com.example.model.CompanyFinancialData
import com.example.provider.FinancialDataProvider
import kotlinx.coroutines.future.await
import org.slf4j.LoggerFactory
import java.security.MessageDigest

class CompanyService(
    private val financialDataProvider: FinancialDataProvider,
    private val financialAnalyzer: FinancialAnalyzer,
    private val promptBuilder: PromptBuilder,
    private val aiClient: AiClient,
    private val validator: ResponseValidator = ResponseValidator(),
    private val cache: ExplanationCache = ExplanationCache(),
    private val store: ExplanationStore = NoOpExplanationStore,
    private val storeTtlMillis: Long = 7L * 24 * 60 * 60 * 1000,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val log = LoggerFactory.getLogger(CompanyService::class.java)

    suspend fun explainCompany(symbol: String): CompanyExplanation {
        val key = symbol.trim().uppercase()
        cache.get(key)?.let { return it }

        val stored = runCatching {
            store.find(key, PromptBuilder.VERSION, aiClient.name, clock() - storeTtlMillis)
        }.onFailure { log.warn("Explanation store read failed for {}", key, it) }.getOrNull()
        if (stored != null) {
            cache.put(key, stored)
            return stored
        }

        val financialData = financialDataProvider.getCompany(key) ?: throw SymbolNotFoundException(key)
        val prompt = buildPrompt(financialData)
        return generateAndStore(key, financialData.companyName, prompt)
    }

    enum class RefreshOutcome { UNCHANGED, REGENERATED }

    /** Re-fetches data and calls the AI only if the prompt differs from the stored one. */
    suspend fun refreshCompany(symbol: String): RefreshOutcome {
        val key = symbol.trim().uppercase()
        val financialData = financialDataProvider.getCompany(key) ?: throw SymbolNotFoundException(key)
        val prompt = buildPrompt(financialData)
        val storedHash = store.findDataHash(key, PromptBuilder.VERSION, aiClient.name)
        if (storedHash == sha256(prompt)) {
            store.touch(key, PromptBuilder.VERSION, aiClient.name)
            return RefreshOutcome.UNCHANGED
        }
        generateAndStore(key, financialData.companyName, prompt)
        return RefreshOutcome.REGENERATED
    }

    private suspend fun buildPrompt(financialData: CompanyFinancialData): String =
        promptBuilder.build(financialAnalyzer.analyze(financialData).await())

    private suspend fun generateAndStore(key: String, companyName: String, prompt: String): CompanyExplanation {
        val aiResponse = aiClient.generate(prompt)

        val validation = validator.validate(aiResponse)
        if (validation.warnings.isNotEmpty()) log.warn("AI response for {}: {}", key, validation.warnings)
        if (!validation.isValid) {
            log.error("AI response for {} rejected: {}", key, validation.errors)
            throw AiGenerationException("AI response failed validation")
        }

        return CompanyExplanation(
            symbol = key,
            company = companyName,
            explanation = aiResponse.summary,
            strengths = aiResponse.strengths,
            risks = aiResponse.risks,
            thingsToWatch = aiResponse.thingsToWatch
        ).also {
            cache.put(key, it)
            runCatching { store.save(key, PromptBuilder.VERSION, aiClient.name, sha256(prompt), it) }
                .onFailure { e -> log.warn("Explanation store write failed for {}", key, e) }
        }
    }

    private fun sha256(text: String) =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}

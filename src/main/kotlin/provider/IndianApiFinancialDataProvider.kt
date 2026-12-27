package com.example.provider

import com.example.ingestion.IndianApiClient
import com.example.model.CompanyFinancialData
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves company data from indianapi.in. The API is queried by company name, so [companies]
 * maps each tracked ticker to the name the API understands. Results are cached to protect the request quota.
 */
class IndianApiFinancialDataProvider(
    private val client: IndianApiClient,
    private val companies: Map<String, String>,
    private val cacheTtlMillis: Long = 6L * 60 * 60 * 1000,
    private val clock: () -> Long = System::currentTimeMillis
) : FinancialDataProvider {

    private class Cached(val data: CompanyFinancialData, val fetchedAt: Long)

    private val cache = ConcurrentHashMap<String, Cached>()
    private val fetchLock = Mutex()
    private val names = companies.mapKeys { it.key.uppercase() }

    override fun symbols(): List<String> = names.keys.toList()

    override suspend fun getCompany(symbol: String): CompanyFinancialData? {
        val key = symbol.trim().uppercase()
        val name = names[key] ?: return null
        fresh(key)?.let { return it }
        return fetchLock.withLock {
            fresh(key) ?: client.fetchStock(name)
                ?.let { IndianApiMapper.map(key, it) }
                ?.also { cache[key] = Cached(it, clock()) }
        }
    }

    private fun fresh(key: String): CompanyFinancialData? =
        cache[key]?.takeIf { clock() - it.fetchedAt < cacheTtlMillis }?.data
}

package com.example.ingestion

import com.example.service.FinancialDataException
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.slf4j.LoggerFactory
import java.io.IOException

/** Thin client for https://stock.indianapi.in. Each call costs one request against the plan quota. */
class IndianApiClient(
    private val apiKey: String,
    private val baseUrl: String = "https://stock.indianapi.in",
    private val http: HttpClient = defaultHttpClient(),
    private val maxAttempts: Int = 3,
    private val backoffMillis: Long = 500
) : AutoCloseable {

    private val log = LoggerFactory.getLogger(IndianApiClient::class.java)

    /** Returns null when the company name is unknown to the API. */
    suspend fun fetchStock(companyName: String): JsonObject? {
        var lastError: Exception? = null
        for (attempt in 1..maxAttempts) {
            try {
                val response = http.get("${baseUrl.trimEnd('/')}/stock") {
                    parameter("name", companyName)
                    header("x-api-key", apiKey)
                }
                when {
                    response.status == HttpStatusCode.NotFound -> return null
                    response.status == HttpStatusCode.Unauthorized || response.status == HttpStatusCode.Forbidden ->
                        throw FinancialDataException("Stock data API rejected the API key (${response.status.value})")
                    response.status.isSuccess() -> return parse(response.bodyAsText())
                    response.status.value == 429 || response.status.value >= 500 -> {
                        lastError = FinancialDataException("Stock data API returned ${response.status.value}")
                        log.warn("Stock data API returned {} for '{}' (attempt {}/{})", response.status.value, companyName, attempt, maxAttempts)
                    }
                    else -> throw FinancialDataException("Stock data API returned ${response.status.value}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                log.warn("Stock data API call failed for '{}' (attempt {}/{}): {}", companyName, attempt, maxAttempts, e.message)
            }
            if (attempt < maxAttempts) delay(backoffMillis * attempt)
        }
        throw FinancialDataException("Stock data API unavailable for '$companyName'", lastError)
    }

    private fun parse(body: String): JsonObject =
        try {
            Json.parseToJsonElement(body) as? JsonObject
                ?: throw FinancialDataException("Stock data API returned an unexpected payload")
        } catch (e: SerializationException) {
            throw FinancialDataException("Stock data API returned invalid JSON", e)
        }

    override fun close() = http.close()

    private companion object {
        fun defaultHttpClient() = HttpClient(CIO) {
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 5_000
            }
        }
    }
}

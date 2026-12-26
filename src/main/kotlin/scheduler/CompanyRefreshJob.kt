package com.example.scheduler

import com.example.provider.FinancialDataProvider
import com.example.service.CompanyService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory

/**
 * Periodically re-fetches financial data and regenerates an explanation only when
 * the prompt input changed (e.g. after an earnings release); otherwise just extends the stored TTL.
 */
class CompanyRefreshJob(
    private val provider: FinancialDataProvider,
    private val service: CompanyService,
    private val intervalMillis: Long,
    private val initialDelayMillis: Long = 60_000
) {
    private val log = LoggerFactory.getLogger(CompanyRefreshJob::class.java)

    suspend fun run() {
        delay(initialDelayMillis)
        while (true) {
            runOnce()
            delay(intervalMillis)
        }
    }

    suspend fun runOnce() {
        var regenerated = 0
        var unchanged = 0
        var failed = 0
        for (symbol in provider.symbols()) {
            try {
                when (service.refreshCompany(symbol)) {
                    CompanyService.RefreshOutcome.REGENERATED -> regenerated++
                    CompanyService.RefreshOutcome.UNCHANGED -> unchanged++
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++
                log.warn("Refresh failed for {}", symbol, e)
            }
        }
        log.info("Refresh done: {} regenerated, {} unchanged, {} failed", regenerated, unchanged, failed)
    }
}

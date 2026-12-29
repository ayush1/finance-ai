package com.example.ai

import com.example.service.AiBudgetExceededException

/**
 * Caps LLM spend by tokens per UTC day. Tracked per instance (in memory), so with N replicas
 * the effective cap is N x [dailyLimit]. Concurrent in-flight calls can overshoot slightly.
 */
class TokenBudget(
    private val dailyLimit: Long,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private var day = dayOf(clock())
    private var used = 0L

    @Synchronized
    fun checkAvailable() {
        rollOver()
        if (used >= dailyLimit) throw AiBudgetExceededException(dailyLimit)
    }

    @Synchronized
    fun record(tokens: Long) {
        rollOver()
        used += tokens
    }

    @Synchronized
    fun usedToday(): Long {
        rollOver()
        return used
    }

    private fun rollOver() {
        val today = dayOf(clock())
        if (today != day) {
            day = today
            used = 0
        }
    }

    private fun dayOf(millis: Long) = millis / 86_400_000L
}

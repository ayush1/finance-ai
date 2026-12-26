package com.example.service

import com.example.model.CompanyExplanation

/** Small in-memory LRU+TTL cache; every cache hit is one LLM call saved. */
class ExplanationCache(
    private val ttlMillis: Long = 24L * 60 * 60 * 1000,
    private val maxEntries: Int = 1000,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private class Entry(val value: CompanyExplanation, val storedAt: Long)

    private val entries = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) = size > maxEntries
    }

    @Synchronized
    fun get(key: String): CompanyExplanation? {
        val entry = entries[key] ?: return null
        if (clock() - entry.storedAt > ttlMillis) {
            entries.remove(key)
            return null
        }
        return entry.value
    }

    @Synchronized
    fun put(key: String, value: CompanyExplanation) {
        entries[key] = Entry(value, clock())
    }
}

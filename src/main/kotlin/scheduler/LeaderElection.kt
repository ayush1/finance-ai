package com.example.scheduler

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.sql.Connection
import javax.sql.DataSource

/** Decides whether this instance should run singleton background work such as the refresh job. */
interface LeaderElection : AutoCloseable {
    suspend fun isLeader(): Boolean
    override fun close() = Unit
}

object AlwaysLeader : LeaderElection {
    override suspend fun isLeader() = true
}

/**
 * Leader election with a Postgres session-level advisory lock held on a dedicated pooled connection.
 * The lock disappears when the leader's connection or process dies, so another replica takes over on its next check.
 * Not compatible with transaction-pooling proxies (e.g. PgBouncer in transaction mode).
 */
class PostgresLeaderElection(
    private val dataSource: DataSource,
    private val lockKey: Long = DEFAULT_LOCK_KEY
) : LeaderElection {
    private val log = LoggerFactory.getLogger(PostgresLeaderElection::class.java)
    private val mutex = Mutex()
    private var held: Connection? = null

    override suspend fun isLeader(): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            held?.let { conn ->
                if (runCatching { conn.isValid(VALIDATE_TIMEOUT_SECONDS) }.getOrDefault(false)) return@withContext true
                log.warn("Lost the leader lock connection; trying to re-acquire")
                runCatching { conn.close() }
                held = null
            }
            tryAcquire()
        }
    }

    private fun tryAcquire(): Boolean {
        val conn = try {
            dataSource.connection
        } catch (e: Exception) {
            log.warn("Could not get a connection for leader election", e)
            return false
        }
        val acquired = try {
            conn.prepareStatement("SELECT pg_try_advisory_lock(?)").use { st ->
                st.setLong(1, lockKey)
                st.executeQuery().use { it.next() && it.getBoolean(1) }
            }
        } catch (e: Exception) {
            log.warn("Leader lock query failed", e)
            false
        }
        if (acquired) {
            held = conn
            log.info("This instance is now the refresh leader")
        } else {
            runCatching { conn.close() }
        }
        return acquired
    }

    override fun close() {
        held?.let { conn ->
            runCatching { conn.prepareStatement("SELECT pg_advisory_unlock(?)").use { it.setLong(1, lockKey); it.executeQuery().close() } }
            runCatching { conn.close() }
        }
        held = null
    }

    companion object {
        const val DEFAULT_LOCK_KEY = 7_240_001L
        private const val VALIDATE_TIMEOUT_SECONDS = 2
    }
}

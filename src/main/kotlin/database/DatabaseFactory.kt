package com.example.database

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.net.URI
import java.net.URLDecoder
import javax.sql.DataSource

object DatabaseFactory {
    class Settings(val jdbcUrl: String, val username: String?, val password: String?)

    /** Accepts `jdbc:postgresql://...` as-is, or the `postgres://user:pass@host:port/db?params` form cloud providers hand out. */
    fun parseUrl(raw: String): Settings {
        val url = raw.trim()
        if (url.startsWith("jdbc:")) return Settings(url, null, null)
        require(url.startsWith("postgres://") || url.startsWith("postgresql://")) {
            "DATABASE_URL must start with postgres://, postgresql:// or jdbc:postgresql://"
        }
        val uri = URI(url)
        val (user, pass) = uri.rawUserInfo?.let { info ->
            val parts = info.split(":", limit = 2).map { URLDecoder.decode(it, Charsets.UTF_8) }
            parts[0] to parts.getOrNull(1)
        } ?: (null to null)
        val port = if (uri.port == -1) "" else ":${uri.port}"
        val query = uri.rawQuery?.let { "?$it" } ?: ""
        return Settings("jdbc:postgresql://${uri.host}$port${uri.rawPath}$query", user, pass)
    }

    fun connect(databaseUrl: String, maxPoolSize: Int = 4): HikariDataSource {
        val settings = parseUrl(databaseUrl)
        val config = HikariConfig().apply {
            jdbcUrl = settings.jdbcUrl
            settings.username?.let { username = it }
            settings.password?.let { password = it }
            maximumPoolSize = maxPoolSize
            minimumIdle = 0
            poolName = "finance-ai"
        }
        return HikariDataSource(config)
    }

    fun createSchema(dataSource: DataSource) {
        dataSource.connection.use { conn ->
            conn.createStatement().use { it.execute(SCHEMA) }
        }
    }

    private const val SCHEMA = """
        CREATE TABLE IF NOT EXISTS company_explanations (
            symbol           TEXT        NOT NULL,
            prompt_version   TEXT        NOT NULL,
            model            TEXT        NOT NULL,
            data_hash        TEXT        NOT NULL,
            explanation_json TEXT        NOT NULL,
            generated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
            PRIMARY KEY (symbol, prompt_version, model)
        )
    """
}

package com.example.security

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.defaultheaders.DefaultHeaders
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.request.header
import java.net.URI
import java.security.MessageDigest
import kotlin.time.Duration.Companion.minutes

const val API_KEY_HEADER = "X-API-Key"
val API_RATE_LIMIT = RateLimitName("api")

/** An empty [apiKeys] set disables authentication (local development only). */
class SecurityConfig(
    val apiKeys: Set<String>,
    val allowedOrigins: List<String> = emptyList(),
    val rateLimitPerMinute: Int = 60
) {
    val authEnabled get() = apiKeys.isNotEmpty()

    companion object {
        /** Fails fast so a deployment can never silently start without authentication. */
        fun fromEnv(env: (String) -> String?): SecurityConfig {
            val keys = env("API_KEYS").splitList().toSet()
            check(keys.isNotEmpty() || env("ALLOW_NO_AUTH") == "true") {
                "API_KEYS is not set (set ALLOW_NO_AUTH=true to run without authentication for local development)"
            }
            keys.forEach { check(it.length >= 16) { "Each API key in API_KEYS must be at least 16 characters" } }
            val limit = env("RATE_LIMIT_PER_MINUTE")?.takeIf { it.isNotBlank() }?.let {
                it.toIntOrNull()?.takeIf { n -> n > 0 } ?: error("RATE_LIMIT_PER_MINUTE must be a positive integer, got '$it'")
            } ?: 60
            return SecurityConfig(keys, env("CORS_ALLOWED_ORIGINS").splitList(), limit)
        }

        private fun String?.splitList() = this.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }
}

class UnauthorizedException : RuntimeException("Missing or invalid API key")

/** Compares SHA-256 digests with a constant-time check so key guesses can't be timed. */
class ApiKeyVerifier(keys: Set<String>) {
    private val digests = keys.map(::sha256)
    val enabled = digests.isNotEmpty()

    fun isValid(candidate: String?): Boolean {
        if (!enabled) return true
        if (candidate.isNullOrEmpty()) return false
        val d = sha256(candidate)
        return digests.fold(false) { found, known -> MessageDigest.isEqual(known, d) or found }
    }

    /** Stable, non-reversible id for a valid key, used to bucket rate limits without holding raw keys. */
    fun id(candidate: String): String = sha256(candidate).joinToString("") { "%02x".format(it) }.take(16)

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
}

class ApiKeyAuthConfig {
    lateinit var verifier: ApiKeyVerifier
}

val ApiKeyAuth = createRouteScopedPlugin("ApiKeyAuth", ::ApiKeyAuthConfig) {
    val verifier = pluginConfig.verifier
    onCall { call ->
        if (!verifier.isValid(call.request.header(API_KEY_HEADER))) throw UnauthorizedException()
    }
}

fun Application.configureSecurity(config: SecurityConfig, verifier: ApiKeyVerifier) {
    install(DefaultHeaders) {
        header("X-Content-Type-Options", "nosniff")
        header("X-Frame-Options", "DENY")
        header("Referrer-Policy", "no-referrer")
        header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")
        header("Strict-Transport-Security", "max-age=31536000; includeSubDomains")
    }

    if (config.allowedOrigins.isNotEmpty()) {
        install(CORS) {
            config.allowedOrigins.forEach { origin ->
                val uri = URI(origin)
                val host = uri.host ?: error("Invalid CORS origin '$origin'")
                allowHost(if (uri.port == -1) host else "$host:${uri.port}", schemes = listOf(uri.scheme))
            }
            allowMethod(HttpMethod.Get)
            allowHeader(API_KEY_HEADER)
            allowHeader(HttpHeaders.ContentType)
            maxAgeInSeconds = 3600
        }
    }

    install(RateLimit) {
        register(API_RATE_LIMIT) {
            rateLimiter(limit = config.rateLimitPerMinute, refillPeriod = 1.minutes)
            requestKey { call ->
                val key = call.request.header(API_KEY_HEADER)
                if (verifier.enabled && verifier.isValid(key)) "key:${verifier.id(key!!)}"
                else "ip:${call.request.origin.remoteAddress}"
            }
        }
    }
}

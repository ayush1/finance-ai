package com.example

import com.example.ai.AiClient
import com.example.ai.MockAiClient
import com.example.ai.OpenAiClient
import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.api.companyRoutes
import com.example.database.DatabaseFactory
import com.example.ingestion.IndianApiClient
import com.example.provider.IndianApiFinancialDataProvider
import com.example.security.API_RATE_LIMIT
import com.example.security.ApiKeyAuth
import com.example.security.ApiKeyVerifier
import com.example.security.SecurityConfig
import com.example.security.UnauthorizedException
import com.example.security.configureSecurity
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.routing.route
import com.example.repository.PostgresExplanationStore
import com.example.scheduler.CompanyRefreshJob
import com.example.service.NoOpExplanationStore
import kotlinx.coroutines.launch
import com.example.service.AiGenerationException
import com.example.service.FinancialDataException
import com.example.service.CompanyService
import com.example.service.SymbolNotFoundException
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(val error: String)

@Serializable
data class HealthResponse(val status: String, val ai: String)

fun Application.module() {
    val apiKey = System.getenv("OPENAI_API_KEY")
    val aiClient: AiClient = if (apiKey.isNullOrBlank()) {
        check(System.getenv("ALLOW_MOCK_AI") == "true") {
            "OPENAI_API_KEY is not set (set ALLOW_MOCK_AI=true to run with fake AI text for local development)"
        }
        log.warn("ALLOW_MOCK_AI=true and OPENAI_API_KEY is not set - using MockAiClient; responses are NOT real")
        MockAiClient()
    } else {
        OpenAiClient(
            apiKey = apiKey,
            model = System.getenv("OPENAI_MODEL") ?: "gpt-4o-mini",
            baseUrl = System.getenv("OPENAI_BASE_URL") ?: "https://api.openai.com/v1"
        )
    }
    monitor.subscribe(ApplicationStopped) { (aiClient as? AutoCloseable)?.close() }

    val store = System.getenv("DATABASE_URL")?.takeIf { it.isNotBlank() }?.let { url ->
        val dataSource = DatabaseFactory.connect(url)
        monitor.subscribe(ApplicationStopped) { dataSource.close() }
        DatabaseFactory.createSchema(dataSource)
        log.info("Explanation store: Postgres")
        PostgresExplanationStore(dataSource)
    } ?: run {
        log.warn("DATABASE_URL is not set - explanations are cached in memory only")
        NoOpExplanationStore
    }
    val ttlHours = System.getenv("EXPLANATION_TTL_HOURS")?.toLongOrNull() ?: (7L * 24)

    val stockApiKey = System.getenv("STOCK_API_KEY")
    check(!stockApiKey.isNullOrBlank()) { "STOCK_API_KEY is not set" }
    val stockClient = IndianApiClient(
        apiKey = stockApiKey,
        baseUrl = System.getenv("INDIAN_API_BASE_URL")?.takeIf { it.isNotBlank() } ?: "https://stock.indianapi.in"
    )
    monitor.subscribe(ApplicationStopped) { stockClient.close() }
    val cacheHours = System.getenv("INDIAN_API_CACHE_HOURS")?.toLongOrNull() ?: 6L
    val provider = IndianApiFinancialDataProvider(
        stockClient,
        parseTrackedCompanies(System.getenv("TRACKED_COMPANIES")),
        cacheTtlMillis = cacheHours * 60 * 60 * 1000
    )
    log.info("Tracking companies: {}", provider.symbols())
    val service = CompanyService(
        provider, FinancialAnalyzer(), PromptBuilder(), aiClient,
        store = store, storeTtlMillis = ttlHours * 60 * 60 * 1000
    )

    val refreshHours = System.getenv("REFRESH_INTERVAL_HOURS")?.toLongOrNull() ?: 24L
    if (store !== NoOpExplanationStore && refreshHours > 0) {
        val job = launch { CompanyRefreshJob(provider, service, refreshHours * 60 * 60 * 1000).run() }
        monitor.subscribe(ApplicationStopped) { job.cancel() }
        log.info("Refresh job enabled every {}h", refreshHours)
    }

    val security = SecurityConfig.fromEnv(System::getenv)
    if (!security.authEnabled) log.warn("ALLOW_NO_AUTH=true - the API is OPEN to anyone who can reach it")
    configureApp(service, aiClient, security)
}

private const val DEFAULT_TRACKED_COMPANIES = "TATASTEEL=Tata Steel,INFY=Infosys,TCS=Tata Consultancy Services"

/** Parses `TICKER=Company Name,TICKER2=Other Name` (the stock API looks companies up by name). */
internal fun parseTrackedCompanies(raw: String?): Map<String, String> =
    (raw?.takeIf { it.isNotBlank() } ?: DEFAULT_TRACKED_COMPANIES)
        .split(',')
        .map { entry ->
            val (symbol, name) = entry.split('=', limit = 2).map { it.trim() }.takeIf { it.size == 2 && it.all(String::isNotEmpty) }
                ?: throw IllegalStateException("Invalid TRACKED_COMPANIES entry '$entry', expected TICKER=Company Name")
            symbol.uppercase() to name
        }
        .toMap()

fun Application.configureApp(service: CompanyService, aiClient: AiClient, security: SecurityConfig) {
    val verifier = ApiKeyVerifier(security.apiKeys)
    configureSecurity(security, verifier)
    install(CallLogging)
    install(ContentNegotiation) { json() }
    install(StatusPages) {
        exception<BadRequestException> { call, e ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(e.message ?: "Bad request"))
        }
        exception<UnauthorizedException> { call, e ->
            call.respond(HttpStatusCode.Unauthorized, ErrorResponse(e.message ?: "Unauthorized"))
        }
        exception<SymbolNotFoundException> { call, e ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(e.message ?: "Not found"))
        }
        exception<AiGenerationException> { call, e ->
            call.application.log.error("AI generation failed", e)
            call.respond(HttpStatusCode.BadGateway, ErrorResponse("Could not generate explanation, please retry"))
        }
        exception<FinancialDataException> { call, e ->
            call.application.log.error("Financial data unavailable", e)
            call.respond(HttpStatusCode.BadGateway, ErrorResponse("Company data is temporarily unavailable, please retry"))
        }
        exception<Throwable> { call, e ->
            call.application.log.error("Unhandled error", e)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Internal server error"))
        }
    }
    routing {
        get("/health") { call.respond(HealthResponse("ok", aiClient.name)) }
        route("/api/v1") {
            install(ApiKeyAuth) { this.verifier = verifier }
            rateLimit(API_RATE_LIMIT) { companyRoutes(service) }
        }
    }
}

package com.example

import com.example.ai.AiClient
import com.example.ai.MockAiClient
import com.example.ai.OpenAiClient
import com.example.ai.PromptBuilder
import com.example.analysis.FinancialAnalyzer
import com.example.api.companyRoutes
import com.example.database.DatabaseFactory
import com.example.provider.MockFinancialDataProviderImpl
import com.example.repository.PostgresExplanationStore
import com.example.scheduler.CompanyRefreshJob
import com.example.service.NoOpExplanationStore
import kotlinx.coroutines.launch
import com.example.service.AiGenerationException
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
        log.warn("OPENAI_API_KEY is not set - using MockAiClient; responses are NOT real")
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

    val provider = MockFinancialDataProviderImpl()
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

    configureApp(service, aiClient)
}

fun Application.configureApp(service: CompanyService, aiClient: AiClient) {
    install(CallLogging)
    install(ContentNegotiation) { json() }
    install(StatusPages) {
        exception<BadRequestException> { call, e ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(e.message ?: "Bad request"))
        }
        exception<SymbolNotFoundException> { call, e ->
            call.respond(HttpStatusCode.NotFound, ErrorResponse(e.message ?: "Not found"))
        }
        exception<AiGenerationException> { call, e ->
            call.application.log.error("AI generation failed", e)
            call.respond(HttpStatusCode.BadGateway, ErrorResponse("Could not generate explanation, please retry"))
        }
        exception<Throwable> { call, e ->
            call.application.log.error("Unhandled error", e)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("Internal server error"))
        }
    }
    routing {
        get("/health") { call.respond(HealthResponse("ok", aiClient.name)) }
        companyRoutes(service)
    }
}

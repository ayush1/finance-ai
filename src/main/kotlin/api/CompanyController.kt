package com.example.api

import com.example.service.CompanyService
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

private val SYMBOL_REGEX = Regex("^[A-Za-z0-9&.\\-]{1,20}$")

fun Route.companyRoutes(service: CompanyService) {
    get("/api/v1/companies/{symbol}/explanation") {
        val symbol = call.parameters["symbol"].orEmpty().trim()
        if (!SYMBOL_REGEX.matches(symbol)) throw BadRequestException("Invalid symbol")
        call.respond(service.explainCompany(symbol))
    }
}

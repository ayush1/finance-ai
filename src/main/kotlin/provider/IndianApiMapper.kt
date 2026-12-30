package com.example.provider

import com.example.model.CompanyFinancialData
import com.example.model.PeerData
import com.example.model.domain.*
import com.example.service.FinancialDataException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.math.abs

/** Maps an indianapi.in `/stock` response onto [CompanyFinancialData]. Amounts are in INR crore. */
object IndianApiMapper {

    private const val HISTORY_YEARS = 5

    // Reported when a company has no net interest burden, so coverage is effectively unbounded.
    private const val UNBOUNDED_INTEREST_COVERAGE = 100.0

    /** Returns null when the payload does not describe a company. */
    fun map(symbol: String, root: JsonObject): CompanyFinancialData? {
        val companyName = root.str("companyName") ?: return null
        val metrics = keyMetrics(root)
        val annual = annualStatements(root)
        val latest = annual.lastOrNull()
        val missing = mutableListOf<String>()

        fun <T> need(name: String, value: T?): T? = value.also { if (it == null) missing += name }

        val revenue = need("revenue", latest?.inc?.get("totalrevenue") ?: latest?.inc?.get("revenue"))
        val netIncome = latest?.inc?.get("netincome")
        val operatingMargin = need(
            "operatingMargin",
            metrics.first("operatingmargintrailing12month") ?: ratioPct(latest?.inc?.get("operatingincome"), revenue)
        )
        val netMargin = need(
            "netMargin",
            metrics.first("netprofitmarginpercenttrailing12month") ?: ratioPct(netIncome, revenue)
        )
        val revenueHistory = annual.mapNotNull { it.inc["totalrevenue"] ?: it.inc["revenue"] }
        val revenueGrowth = need(
            "revenueGrowth",
            metrics.first("revenuechangepercentttmpoverttm") ?: growthPct(revenueHistory)
        )
        val roe = need(
            "roe",
            metrics.first("returnonaverageequitytrailing12month", "returnonaverageequitymostrecentfiscalyear")
        )
        val roce = metrics.first("returnoninvestmenttrailing12month", "returnoninvestmentmostrecentfiscalyear") ?: roe

        val ocf = need("operatingCashFlow", latest?.cas?.get("cashfromoperatingactivities"))
        val capex = need("capex", latest?.cas?.get("capitalexpenditures")?.let(::abs))

        val totalDebt = need("totalDebt", latest?.bal?.get("totaldebt"))
        val equity = need("equity", latest?.bal?.get("totalequity"))
        val debtToEquity = need(
            "debtToEquity",
            metrics.first("totaldebtpertotalequitymostrecentquarter", "totaldebtpertotalequitymostrecentfiscalyear")
                ?: ratio(totalDebt, equity)
        )
        val currentRatio = need(
            "currentRatio",
            metrics.first("currentratiomostrecentquarter", "currentratiomostrecentfiscalyear")
                ?: ratio(latest?.bal?.get("totalcurrentassets"), latest?.bal?.get("totalcurrentliabilities"))
        )
        val interestCoverage = need(
            "interestCoverage",
            metrics.first("netinterestcoveragemostrecentfiscalyear", "netinterestcoveragetrailing12month")
                ?: computedInterestCoverage(latest)
        )

        val pe = need(
            "pe",
            metrics.first("pperebasicexcludingextraordinaryitemsttm", "ppereexcludingextraordinaryitemsmostrecentfiscalyear")
        )
        val pb = need("pb", metrics.first("pricetobookmostrecentquarter", "pricetobookmostrecentfiscalyear"))

        val holdings = latestHoldings(root)
        val promoter = need("promoterHolding", holdings["promoter"])
        val fii = holdings["fii"]
        val mf = holdings["mf"]

        if (missing.isNotEmpty()) {
            throw FinancialDataException("Incomplete data for $symbol from stock data API; missing: ${missing.joinToString()}")
        }

        return CompanyFinancialData(
            symbol = symbol,
            companyName = companyName,
            industry = root.str("industry") ?: root.obj("companyProfile")?.str("mgIndustry") ?: "Unknown",
            marketCap = metrics.first("marketcap"),
            business = BusinessInputs(revenue!!, operatingMargin!!, netMargin!!),
            growth = GrowthInputs(
                revenueGrowth = revenueGrowth!!,
                revenueHistory = revenueHistory,
                earningsGrowth = metrics.first("epschangepercentttmoverttm")
            ),
            profitability = ProfitabilityInputs(
                roe = roe!!,
                roce = roce!!,
                operatingMargin = operatingMargin,
                netMargin = netMargin,
                profitHistory = annual.mapNotNull { ratioPct(it.inc["netincome"], it.bal["totalequity"]) }
            ),
            cashFlow = CashFlowInputs(
                operatingCashFlow = ocf!!,
                freeCashFlow = ocf - capex!!,
                capex = capex,
                ocfToNetIncome = if (netIncome != null && netIncome > 0) ocf / netIncome else 0.0,
                cashFlowHistory = annual.mapNotNull { it.cas["cashfromoperatingactivities"] }
            ),
            debt = DebtInputs(
                debtToEquity = debtToEquity!!,
                interestCoverage = interestCoverage!!,
                currentRatio = currentRatio!!,
                totalDebt = totalDebt!!,
                equity = equity!!,
                debtHistory = annual.mapNotNull { ratio(it.bal["totaldebt"], it.bal["totalequity"]) }
            ),
            valuation = ValuationInputs(
                pe = pe!!,
                pb = pb!!,
                peg = metrics.first("pegratio"),
                dividendYield = metrics.first("currentdividendyieldcommonstockprimaryissueltm"),
                priceToSales = metrics.first("pricetosalestrailing12month")
            ),
            ownership = OwnershipInputs(
                promoterHolding = promoter!!,
                institutionalHolding = listOfNotNull(fii, mf).takeIf { it.isNotEmpty() }?.sum(),
                fiiHolding = fii
            ),
            peers = peers(root)
        )
    }

    private fun peers(root: JsonObject): PeerData {
        val list = (root.obj("companyProfile")?.get("peerCompanyList") as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
        // A loss-making peer has no meaningful P/E, so non-positive values are dropped.
        fun values(key: String, positiveOnly: Boolean = false) =
            list.mapNotNull { it[key].num() }.filter { !positiveOnly || it > 0 }
        return PeerData(
            roe = values("returnOnAverageEquityTrailing12Month"),
            netMargin = values("netProfitMarginPercentTrailing12Month"),
            pe = values("priceToEarningsValueRatio", positiveOnly = true)
        )
    }

    private class Period(val inc: Map<String, Double>, val bal: Map<String, Double>, val cas: Map<String, Double>)

    private fun annualStatements(root: JsonObject): List<Period> =
        (root["financials"] as? JsonArray).orEmpty()
            .mapNotNull { it as? JsonObject }
            .filter { it.str("Type") == "Annual" }
            .sortedBy { it.str("EndDate") }
            .takeLast(HISTORY_YEARS)
            .map { entry ->
                val statements = entry.obj("stockFinancialMap")
                Period(
                    inc = statements.lines("INC"),
                    bal = statements.lines("BAL"),
                    cas = statements.lines("CAS")
                )
            }

    private fun JsonObject?.lines(section: String): Map<String, Double> {
        val out = HashMap<String, Double>()
        (this?.get(section) as? JsonArray).orEmpty().forEach { item ->
            val line = item as? JsonObject ?: return@forEach
            val key = line.str("key")?.let(::normalize) ?: return@forEach
            line["value"].num()?.let { out.putIfAbsent(key, it) }
        }
        return out
    }

    private class Metrics(private val values: Map<String, Double>) {
        fun first(vararg keys: String): Double? = keys.firstNotNullOfOrNull { values[it] }
    }

    // The API's key names contain typos and stray characters (e.g. a trailing ")"), so match on a normalised form.
    private fun keyMetrics(root: JsonObject): Metrics {
        val out = HashMap<String, Double>()
        root.obj("keyMetrics")?.values?.forEach { group ->
            (group as? JsonArray).orEmpty().forEach { item ->
                val metric = item as? JsonObject ?: return@forEach
                val key = metric.str("key")?.let(::normalize) ?: return@forEach
                metric["value"].num()?.let { out.putIfAbsent(key, it) }
            }
        }
        return Metrics(out)
    }

    private fun latestHoldings(root: JsonObject): Map<String, Double> =
        (root["shareholding"] as? JsonArray).orEmpty().mapNotNull { category ->
            val obj = category as? JsonObject ?: return@mapNotNull null
            val name = obj.str("displayName")?.lowercase() ?: return@mapNotNull null
            val latest = (obj["categories"] as? JsonArray).orEmpty()
                .mapNotNull { it as? JsonObject }
                .maxByOrNull { it.str("holdingDate").orEmpty() }
            latest?.get("percentage").num()?.let { name to it }
        }.toMap()

    private fun computedInterestCoverage(latest: Period?): Double? {
        val operatingIncome = latest?.inc?.get("operatingincome") ?: return null
        val netInterest = latest.inc["interestincexpnetnonoptotal"] ?: return null
        return if (netInterest < 0) operatingIncome / abs(netInterest) else UNBOUNDED_INTEREST_COVERAGE
    }

    private fun ratio(numerator: Double?, denominator: Double?): Double? =
        if (numerator != null && denominator != null && denominator != 0.0) numerator / denominator else null

    private fun ratioPct(numerator: Double?, denominator: Double?): Double? = ratio(numerator, denominator)?.times(100)

    private fun growthPct(history: List<Double>): Double? =
        if (history.size >= 2) ratioPct(history.last() - history[history.size - 2], history[history.size - 2]) else null

    private fun normalize(key: String) = key.filter { it.isLetterOrDigit() }.lowercase()

    private fun JsonElement?.num(): Double? = (this as? JsonPrimitive)?.contentOrNull?.trim()?.toDoubleOrNull()

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
}

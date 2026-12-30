package com.example.model

/** Metric values of similar listed companies, taken from the stock data API's peer list. */
data class PeerData(
    val roe: List<Double> = emptyList(),
    val netMargin: List<Double> = emptyList(),
    val pe: List<Double> = emptyList()
)

/** Medians across similar companies; a metric is null when too few peers report it. */
data class PeerSummary(
    val roe: Double? = null,
    val netMargin: Double? = null,
    val pe: Double? = null
) {
    val isEmpty get() = roe == null && netMargin == null && pe == null
}

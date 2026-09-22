package com.example.analysis

import com.example.model.domain.*
import kotlin.math.pow
import kotlin.math.sqrt
import java.util.concurrent.CompletableFuture

/**
 * Base class for all dimension analyzers
 * Provides common utilities for trend analysis, peer comparison, and evidence building
 * All analysis methods are async (non-blocking)
 */
abstract class DimensionAnalyzer<T> {
    
    /**
     * Calculate CAGR (Compound Annual Growth Rate)
     */
    protected fun calculateCAGR(values: List<Double>): Double? {
        if (values.size < 2) return null
        val startValue = values.first()
        val endValue = values.last()
        if (startValue <= 0) return null
        
        val n = values.size - 1.0
        return (((endValue / startValue).pow(1.0 / n)) - 1.0) * 100.0
    }
    
    /**
     * Calculate volatility (standard deviation)
     */
    protected fun calculateVolatility(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = values.average()
        val variance = values.map { (it - mean).pow(2.0) }.average()
        return sqrt(variance)
    }
    
    /**
     * Build trend summary from historical values
     */
    protected fun buildTrendSummary(
        values: List<Double>,
        startYear: Int = 2019
    ): TrendSummary {
        val trends = values.mapIndexed { index, value ->
            val year = startYear + index
            val yoyChange = if (index > 0) {
                ((value - values[index - 1]) / values[index - 1]) * 100.0
            } else {
                null
            }
            Trend(year, value, yoyChange)
        }
        
        val avg = values.average()
        val sorted = values.sorted()
        val median = if (sorted.size % 2 == 0) {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        } else {
            sorted[sorted.size / 2]
        }
        
        val volatility = calculateVolatility(values)
        val trend = determineTrend(values)
        val cagr = calculateCAGR(values)
        
        return TrendSummary(
            values = trends,
            average = avg,
            median = median,
            volatility = volatility,
            trend = trend,
            cagr = cagr
        )
    }
    
    /**
     * Determine trend direction
     */
    protected fun determineTrend(values: List<Double>): String {
        if (values.size < 2) return "Insufficient Data"
        
        val recent = values.takeLast(3).average()
        val earlier = values.dropLast(3).average()
        
        val change = ((recent - earlier) / earlier.coerceAtLeast(0.001)) * 100.0
        
        return when {
            change > 10.0 -> "Improving"
            change < -10.0 -> "Declining"
            else -> "Stable"
        }
    }
    
    /**
     * Create evidence for a metric - capture raw facts, let AI decide rating
     */
    protected fun createEvidence(
        metric: String,
        value: Double,
        benchmark: Double? = null,
        rationale: String
    ): Evidence {
        // Don't assign rating - just capture the facts
        return Evidence(
            metric = metric,
            value = value,
            benchmark = benchmark,
            rating = "Neutral",  // AI will interpret based on facts
            rationale = rationale
        )
    }
    
    /**
     * Build assessment with raw metrics
     * Omit rating - let AI decide the interpretation based on percentile, metrics, and context
     */
    protected fun buildAssessment(
        percentile: Double,
        confidence: Double,
        summary: String
    ): Assessment {
        // Rating is left empty - AI will interpret based on percentile and evidence
        return Assessment(
            rating = "",  // Empty for AI to decide
            percentile = percentile,
            confidence = confidence,
            summary = summary
        )
    }
    
    /**
     * Helper: wrap synchronous analysis in CompletableFuture
     */
    protected fun <U> async(block: () -> U): CompletableFuture<U> {
        return CompletableFuture.supplyAsync(block)
    }
    
    /**
     * Build peer comparison
     */
    protected fun buildPeerComparison(
        value: Double,
        peerValues: List<Double>
    ): PeerComparison {
        val sorted = peerValues.sorted()
        val percentile = (sorted.count { it < value }.toDouble() / peerValues.size) * 100.0
        val peerAverage = peerValues.average()
        val peerMedian = if (sorted.size % 2 == 0) {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        } else {
            sorted[sorted.size / 2]
        }
        val stdDev = calculateVolatility(peerValues)
        val score = percentile  // 0-100 directly maps to percentile
        val relativeToAverage = if (peerAverage != 0.0) value / peerAverage else 1.0
        
        return PeerComparison(
            percentile = percentile,
            peerAverage = peerAverage,
            peerMedian = peerMedian,
            peerStdDev = stdDev,
            score = score,
            relativeToAverage = relativeToAverage
        )
    }
    
    /**
     * Analyze - must be implemented by subclasses
     * Returns CompletableFuture for async/parallel execution
     */
    abstract fun analyze(
        inputs: T,
        peerData: List<Double>? = null
    ): CompletableFuture<DimensionAnalysis<T>>
}

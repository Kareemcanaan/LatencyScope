package com.latencyscope

import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Active implementation of LatencyTrace that records spans in memory.
 * Thread-safe implementation using synchronized collections.
 */
internal class ActiveTrace(
    override val traceId: String,
    override val actionName: String,
    val metadata: TraceMetadata,
    val startTime: Long,
    private val config: LatencyScopeConfig,
    private val onFinish: (ActiveTrace) -> Unit
) : LatencyTrace {
    
    private val spans = Collections.synchronizedList(mutableListOf<Span>())
    private val isFinished = AtomicBoolean(false)
    
    override fun mark(label: String, metadata: Map<String, String>) {
        if (isFinished.get()) {
            // Ignore marks on finished traces
            return
        }
        
        val timestamp = config.clockProvider.elapsedRealtime()
        val span = Span(
            label = label,
            timestamp = timestamp,
            metadata = metadata
        )
        
        spans.add(span)
    }
    
    override fun finish() {
        if (isFinished.compareAndSet(false, true)) {
            // Only finish once
            onFinish(this)
        }
    }
    
    /**
     * Get all recorded spans. Returns a copy to prevent external modification.
     */
    fun getSpans(): List<Span> {
        return spans.toList()
    }
    
    /**
     * Calculate the total duration of this trace.
     * Returns the time from start to the last recorded span, or current time if no spans.
     */
    fun calculateDuration(): Long {
        val endTime = if (spans.isEmpty()) {
            config.clockProvider.elapsedRealtime()
        } else {
            spans.maxOfOrNull { it.timestamp } ?: config.clockProvider.elapsedRealtime()
        }
        return endTime - startTime
    }
    
    /**
     * Check if this trace has been finished.
     */
    fun isFinished(): Boolean = isFinished.get()
    
    /**
     * Convert this active trace to a persisted trace for storage.
     */
    fun toPersistedTrace(): PersistedTrace {
        val endTime = config.clockProvider.elapsedRealtime()
        val duration = calculateDuration()
        
        return PersistedTrace(
            traceId = traceId,
            actionName = actionName,
            startTimeMs = startTime,
            endTimeMs = endTime,
            durationMs = duration,
            environment = config.environment,
            feature = metadata.feature,
            actionType = metadata.actionType,
            isComplete = isFinished.get(),
            createdAt = System.currentTimeMillis()
        )
    }
}

/**
 * Represents a single span within a trace.
 */
data class Span(
    val label: String,
    val timestamp: Long,
    val parentSpanId: Long? = null,
    val metadata: Map<String, String> = emptyMap()
)
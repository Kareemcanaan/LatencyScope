package com.latencyscope

/**
 * Core interface for tracing latency of user actions.
 * Represents a single trace that can record timestamped spans.
 */
interface LatencyTrace {
    /**
     * Unique identifier for this trace.
     */
    val traceId: String
    
    /**
     * The name of the action being traced.
     */
    val actionName: String
    
    /**
     * Record a timestamped span within this trace.
     * 
     * @param label A descriptive label for this span
     * @param metadata Optional key-value pairs for additional context
     */
    fun mark(label: String, metadata: Map<String, String> = emptyMap())
    
    /**
     * Complete this trace and trigger persistence.
     * After calling finish(), no more marks should be recorded.
     */
    fun finish()
}
package com.latencyscope

/**
 * No-operation implementation of LatencyTrace for disabled or unsampled scenarios.
 * All operations are no-ops to minimize overhead when tracing is not needed.
 */
internal object NoOpTrace : LatencyTrace {
    override val traceId: String = "noop"
    override val actionName: String = "noop"
    
    override fun mark(label: String, metadata: Map<String, String>) {
        // No-op
    }
    
    override fun finish() {
        // No-op
    }
}
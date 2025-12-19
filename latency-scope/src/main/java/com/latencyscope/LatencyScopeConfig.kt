package com.latencyscope

/**
 * Configuration for LatencyScope behavior.
 */
data class LatencyScopeConfig(
    /**
     * Whether tracing is enabled. When false, all operations are no-ops.
     */
    val enabled: Boolean = true,
    
    /**
     * Sampling rate between 0.0 and 1.0. Only this proportion of traces will be recorded.
     */
    val samplingRate: Float = 1.0f,
    
    /**
     * Environment label to associate with traces (e.g., "debug", "staging", "release").
     */
    val environment: String = "debug",
    
    /**
     * Maximum number of traces to store. Older traces are deleted when this limit is exceeded.
     */
    val maxStoredTraces: Int = 5000,
    
    /**
     * Duration threshold in milliseconds above which traces are considered slow.
     */
    val slowTraceThresholdMs: Long = 1000,
    
    /**
     * Timeout for unfinished traces in milliseconds. Traces not finished within this time
     * are marked as incomplete.
     */
    val unfinishedTraceTimeoutMs: Long = 30000,
    
    /**
     * Clock provider for time measurements. Use FakeClockProvider for testing.
     */
    val clockProvider: ClockProvider = SystemClockProvider()
) {
    init {
        require(samplingRate in 0.0f..1.0f) { "Sampling rate must be between 0.0 and 1.0" }
        require(maxStoredTraces > 0) { "Max stored traces must be positive" }
        require(slowTraceThresholdMs > 0) { "Slow trace threshold must be positive" }
        require(unfinishedTraceTimeoutMs > 0) { "Unfinished trace timeout must be positive" }
    }
}
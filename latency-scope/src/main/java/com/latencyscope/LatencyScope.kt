package com.latencyscope

import kotlinx.coroutines.flow.flowOf

/**
 * Main entry point for LatencyScope tracing functionality.
 */
object LatencyScope {
    private var isInitialized = false
    private lateinit var config: LatencyScopeConfig
    private lateinit var traceManager: TraceManager
    
    /**
     * Initialize LatencyScope with the provided configuration.
     * Must be called before using any tracing functionality.
     */
    fun initialize(config: LatencyScopeConfig) {
        this.config = config
        
        // Create sampling strategy
        val samplingStrategy = RandomSamplingStrategy(config.samplingRate)
        
        // TODO: Create repository when persistence layer is implemented
        val repository = object : TraceRepository {
            override suspend fun saveTrace(trace: PersistedTrace) {}
            override fun getRecentTraces(limit: Int) = kotlinx.coroutines.flow.flowOf(emptyList<PersistedTrace>())
            override suspend fun getTrace(traceId: String): PersistedTrace? = null
            override suspend fun getSpansForTrace(traceId: String): List<PersistedSpan> = emptyList()
            override suspend fun getTraceCount(): Int = 0
            override suspend fun deleteOldestTraces(count: Int) {}
            override suspend fun clearAllData() {}
        }
        
        // Create trace manager
        this.traceManager = TraceManager(config, repository, samplingStrategy)
        this.isInitialized = true
    }
    
    /**
     * Start a new trace for the given action.
     * 
     * @param actionName Name of the action being traced
     * @param metadata Optional metadata for organization and filtering
     * @return A LatencyTrace instance, or null if tracing is disabled or not sampled
     */
    fun startTrace(actionName: String, metadata: TraceMetadata = TraceMetadata()): LatencyTrace? {
        if (!isInitialized) {
            throw IllegalStateException("LatencyScope must be initialized before use")
        }
        
        return traceManager.startTrace(actionName, metadata)
    }
    
    /**
     * Check if tracing is currently enabled.
     */
    fun isEnabled(): Boolean {
        return isInitialized && config.enabled
    }
    
    /**
     * Clear all stored trace data.
     */
    suspend fun clearAllData() {
        if (!isInitialized) return
        
        // TODO: Implement data clearing when repository is fully implemented
        // For now, we can clear active traces
        traceManager.markIncompleteTraces()
    }
    
    /**
     * Get the current configuration (for testing purposes).
     */
    internal fun getConfig(): LatencyScopeConfig? {
        return if (isInitialized) config else null
    }
    
    /**
     * Get the trace manager (for testing purposes).
     */
    internal fun getTraceManager(): TraceManager? {
        return if (isInitialized) traceManager else null
    }
}
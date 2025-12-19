package com.latencyscope

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Internal class responsible for managing trace lifecycle and sampling.
 * Thread-safe implementation for concurrent trace creation and management.
 */
internal class TraceManager(
    private val config: LatencyScopeConfig,
    private val repository: TraceRepository,
    private val samplingStrategy: SamplingStrategy
) {
    private val activeTraces = ConcurrentHashMap<String, ActiveTrace>()
    
    /**
     * Start a new trace with the given action name and metadata.
     * Returns null if tracing is disabled or the trace is not sampled.
     */
    fun startTrace(actionName: String, metadata: TraceMetadata): LatencyTrace? {
        if (!config.enabled) {
            return NoOpTrace
        }
        
        if (!samplingStrategy.shouldSample()) {
            return NoOpTrace
        }
        
        val traceId = UUID.randomUUID().toString()
        val startTime = config.clockProvider.elapsedRealtime()
        
        val trace = ActiveTrace(
            traceId = traceId,
            actionName = actionName,
            metadata = metadata,
            startTime = startTime,
            config = config,
            onFinish = { finishedTrace -> finishTrace(finishedTrace) }
        )
        
        activeTraces[traceId] = trace
        return trace
    }
    
    /**
     * Called when a trace is finished. Removes it from active traces and persists it.
     */
    private fun finishTrace(trace: ActiveTrace) {
        activeTraces.remove(trace.traceId)
        // TODO: Persist to repository (will be implemented in later tasks)
        // For now, we just remove from active traces
    }
    
    /**
     * Get the number of currently active traces.
     */
    fun getActiveTraceCount(): Int = activeTraces.size
    
    /**
     * Mark incomplete traces that have exceeded the timeout.
     * This should be called periodically to clean up abandoned traces.
     */
    fun markIncompleteTraces() {
        val currentTime = config.clockProvider.elapsedRealtime()
        val timeoutThreshold = currentTime - config.unfinishedTraceTimeoutMs
        
        val timedOutTraces = activeTraces.values.filter { trace ->
            trace.startTime < timeoutThreshold
        }
        
        timedOutTraces.forEach { trace ->
            activeTraces.remove(trace.traceId)
            // Mark as incomplete and persist
            // TODO: Implement incomplete trace handling in repository
            // For now, we just remove them from active traces
        }
    }
    
    /**
     * Get all currently active traces. Used for testing and debugging.
     */
    internal fun getActiveTraces(): Collection<ActiveTrace> = activeTraces.values.toList()
}
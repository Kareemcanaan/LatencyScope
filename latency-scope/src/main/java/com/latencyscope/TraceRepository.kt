package com.latencyscope

import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for persisting and retrieving trace data.
 */
interface TraceRepository {
    /**
     * Save a completed trace to persistent storage.
     * This operation should be performed asynchronously.
     */
    suspend fun saveTrace(trace: PersistedTrace)
    
    /**
     * Retrieve recent traces, ordered by creation time (newest first).
     */
    fun getRecentTraces(limit: Int): Flow<List<PersistedTrace>>
    
    /**
     * Get a specific trace by its ID.
     */
    suspend fun getTrace(traceId: String): PersistedTrace?
    
    /**
     * Get all spans for a specific trace.
     */
    suspend fun getSpansForTrace(traceId: String): List<PersistedSpan>
    
    /**
     * Get the total number of stored traces.
     */
    suspend fun getTraceCount(): Int
    
    /**
     * Delete the oldest traces to maintain the configured limit.
     */
    suspend fun deleteOldestTraces(count: Int)
    
    /**
     * Delete all stored traces and spans.
     */
    suspend fun clearAllData()
}

/**
 * Represents a trace that has been persisted to storage.
 */
data class PersistedTrace(
    val traceId: String,
    val actionName: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val environment: String,
    val feature: String?,
    val actionType: String?,
    val isComplete: Boolean,
    val createdAt: Long
)

/**
 * Represents a span that has been persisted to storage.
 */
data class PersistedSpan(
    val spanId: Long = 0,
    val traceId: String,
    val label: String,
    val timestampMs: Long,
    val parentSpanId: Long?,
    val metadata: Map<String, String>
)
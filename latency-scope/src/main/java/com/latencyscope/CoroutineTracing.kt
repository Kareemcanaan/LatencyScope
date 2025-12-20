package com.latencyscope

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext

/**
 * Coroutine context element that carries a LatencyTrace through coroutine execution.
 * This allows automatic trace propagation across suspend function boundaries.
 */
class TraceContext(val trace: LatencyTrace) : AbstractCoroutineContextElement(TraceContext) {
    companion object Key : CoroutineContext.Key<TraceContext>
}

/**
 * Extension function to wrap a suspend function with automatic timing measurement.
 * Records start and end marks around the execution of the provided block.
 * 
 * If the trace is a NoOpTrace (disabled or unsampled), the block is executed
 * normally without any tracing overhead.
 * 
 * @param label A descriptive label for this operation
 * @param block The suspend function to execute and measure
 * @return The result of the block execution
 */
suspend fun <T> LatencyTrace.wrapSuspend(
    label: String,
    block: suspend () -> T
): T {
    // Handle disabled/unsampled traces by executing block without tracing
    if (this is NoOpTrace) {
        return block()
    }
    
    // Record start mark
    mark("${label}_start")
    
    return try {
        // Execute the block
        val result = block()
        
        // Record end mark on success
        mark("${label}_end")
        
        result
    } catch (e: Exception) {
        // Record end mark with error on failure
        mark("${label}_end", mapOf("error" to (e.message ?: "unknown")))
        
        // Re-throw the exception
        throw e
    }
}

/**
 * Extension function to create a new CoroutineScope with the given trace in its context.
 * This enables trace propagation to child coroutines launched within this scope.
 * 
 * @param trace The LatencyTrace to propagate
 * @return A new CoroutineScope with the trace in its context
 */
fun CoroutineScope.withTrace(trace: LatencyTrace): CoroutineScope {
    return CoroutineScope(coroutineContext + TraceContext(trace))
}

/**
 * Get the current trace from the coroutine context, if available.
 * Falls back to ThreadLocal storage if not found in context.
 * 
 * @return The LatencyTrace from the context or ThreadLocal, or null if not present
 */
fun CoroutineContext.getTrace(): LatencyTrace? {
    return this[TraceContext]?.trace ?: TraceContextHolder.getCurrentTrace()
}

/**
 * Get the current trace from the coroutine context or ThreadLocal storage.
 * This is a convenience function that checks both sources.
 * 
 * @return The current LatencyTrace, or null if not present
 */
suspend fun getCurrentTrace(): LatencyTrace? {
    return kotlin.coroutines.coroutineContext.getTrace()
}

/**
 * Execute a suspend block with the trace set in both coroutine context and ThreadLocal.
 * This ensures maximum compatibility with both coroutine-aware and legacy code.
 * 
 * @param trace The trace to use during execution
 * @param block The suspend block to execute
 * @return The result of the block execution
 */
suspend fun <T> withTraceContext(trace: LatencyTrace?, block: suspend () -> T): T {
    return TraceContextHolder.withTrace(trace) {
        if (trace != null) {
            kotlinx.coroutines.withContext(TraceContext(trace)) {
                block()
            }
        } else {
            block()
        }
    }
}

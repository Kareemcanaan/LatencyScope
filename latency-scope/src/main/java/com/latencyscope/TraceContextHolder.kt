package com.latencyscope

/**
 * Thread-local storage for the current active trace.
 * This enables trace propagation across synchronous operations and provides
 * a fallback mechanism for contexts where coroutine context is not available.
 * 
 * This is particularly useful for:
 * - Network interceptors that need to access the current trace
 * - Synchronous code that needs to participate in tracing
 * - Bridging between coroutine and non-coroutine code
 */
object TraceContextHolder {
    private val threadLocal = ThreadLocal<LatencyTrace?>()
    
    /**
     * Set the current trace for this thread.
     * 
     * @param trace The trace to set as current, or null to clear
     */
    fun setCurrentTrace(trace: LatencyTrace?) {
        threadLocal.set(trace)
    }
    
    /**
     * Get the current trace for this thread.
     * 
     * @return The current trace, or null if no trace is active
     */
    fun getCurrentTrace(): LatencyTrace? {
        return threadLocal.get()
    }
    
    /**
     * Clear the current trace for this thread.
     * This is equivalent to calling setCurrentTrace(null).
     */
    fun clearCurrentTrace() {
        threadLocal.remove()
    }
    
    /**
     * Execute a block of code with a specific trace set as the current trace.
     * The trace is automatically cleared after the block completes, even if an exception is thrown.
     * 
     * @param trace The trace to use during block execution, or null for no trace
     * @param block The code to execute
     * @return The result of the block execution
     */
    inline fun <T> withTrace(trace: LatencyTrace?, block: () -> T): T {
        val previousTrace = getCurrentTrace()
        try {
            setCurrentTrace(trace)
            return block()
        } finally {
            setCurrentTrace(previousTrace)
        }
    }
}

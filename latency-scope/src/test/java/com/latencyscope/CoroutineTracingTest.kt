package com.latencyscope

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class CoroutineTracingTest : StringSpec({
    
    "wrapSuspend should record start and end marks" {
        val fakeClock = FakeClockProvider()
        val config = LatencyScopeConfig(
            enabled = true,
            samplingRate = 1.0f,
            clockProvider = fakeClock
        )
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        trace shouldNotBe null
        trace!!.shouldBeInstanceOf<ActiveTrace>()
        
        val activeTrace = trace as ActiveTrace
        
        runBlocking {
            trace.wrapSuspend("test_operation") {
                fakeClock.advance(100)
                "result"
            }
        }
        
        val spans = activeTrace.getSpans()
        spans.size shouldBe 2
        spans[0].label shouldBe "test_operation_start"
        spans[1].label shouldBe "test_operation_end"
    }
    
    "wrapSuspend should record error on exception" {
        val fakeClock = FakeClockProvider()
        val config = LatencyScopeConfig(
            enabled = true,
            samplingRate = 1.0f,
            clockProvider = fakeClock
        )
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        trace shouldNotBe null
        trace!!.shouldBeInstanceOf<ActiveTrace>()
        
        val activeTrace = trace as ActiveTrace
        
        runBlocking {
            try {
                trace.wrapSuspend("failing_operation") {
                    fakeClock.advance(50)
                    throw RuntimeException("Test error")
                }
            } catch (e: RuntimeException) {
                // Expected
            }
        }
        
        val spans = activeTrace.getSpans()
        spans.size shouldBe 2
        spans[0].label shouldBe "failing_operation_start"
        spans[1].label shouldBe "failing_operation_end"
        spans[1].metadata["error"] shouldBe "Test error"
    }
    
    "wrapSuspend should be no-op for NoOpTrace" {
        val config = LatencyScopeConfig(enabled = false)
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        trace shouldBe NoOpTrace
        
        runBlocking {
            val result = trace!!.wrapSuspend("test_operation") {
                "result"
            }
            result shouldBe "result"
        }
        
        // No spans should be recorded for NoOpTrace
        // We can't directly verify this since NoOpTrace doesn't expose spans,
        // but the fact that no exception was thrown confirms it works
    }
    
    "TraceContext should propagate through coroutine context" {
        val fakeClock = FakeClockProvider()
        val config = LatencyScopeConfig(
            enabled = true,
            samplingRate = 1.0f,
            clockProvider = fakeClock
        )
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        trace shouldNotBe null
        
        runBlocking {
            withTraceContext(trace) {
                val currentTrace = getCurrentTrace()
                currentTrace shouldBe trace
            }
        }
    }
    
    "TraceContextHolder should manage ThreadLocal correctly" {
        val fakeClock = FakeClockProvider()
        val config = LatencyScopeConfig(
            enabled = true,
            samplingRate = 1.0f,
            clockProvider = fakeClock
        )
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        trace shouldNotBe null
        
        // Initially no trace
        TraceContextHolder.getCurrentTrace() shouldBe null
        
        // Set trace
        TraceContextHolder.setCurrentTrace(trace)
        TraceContextHolder.getCurrentTrace() shouldBe trace
        
        // Clear trace
        TraceContextHolder.clearCurrentTrace()
        TraceContextHolder.getCurrentTrace() shouldBe null
        
        // Test withTrace block
        TraceContextHolder.withTrace(trace) {
            TraceContextHolder.getCurrentTrace() shouldBe trace
        }
        
        // Should be cleared after block
        TraceContextHolder.getCurrentTrace() shouldBe null
    }
})
package com.latencyscope

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf

class CoreTracingTest : StringSpec({
    
    "should create active trace when enabled and sampled" {
        val fakeClock = FakeClockProvider()
        val config = LatencyScopeConfig(
            enabled = true,
            samplingRate = 1.0f, // Always sample
            clockProvider = fakeClock
        )
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        
        trace shouldNotBe null
        trace!!.actionName shouldBe "test_action"
        trace.traceId shouldNotBe "noop"
    }
    
    "should return NoOpTrace when disabled" {
        val config = LatencyScopeConfig(enabled = false)
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        
        trace shouldBe NoOpTrace
    }
    
    "should return NoOpTrace when sampling rate is 0" {
        val config = LatencyScopeConfig(
            enabled = true,
            samplingRate = 0.0f // Never sample
        )
        
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test_action")
        
        trace shouldBe NoOpTrace
    }
    
    "should record marks in active trace" {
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
        
        // Record some marks
        fakeClock.advance(100)
        trace.mark("step1")
        
        fakeClock.advance(200)
        trace.mark("step2", mapOf("key" to "value"))
        
        // Verify spans were recorded
        val spans = activeTrace.getSpans()
        spans.size shouldBe 2
        spans[0].label shouldBe "step1"
        spans[1].label shouldBe "step2"
        spans[1].metadata["key"] shouldBe "value"
    }
    
    "should calculate duration correctly" {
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
        
        // Advance time and add marks
        fakeClock.advance(100)
        trace.mark("step1")
        
        fakeClock.advance(200)
        trace.mark("step2")
        
        // Duration should be from start to last mark
        activeTrace.calculateDuration() shouldBe 300
    }
    
    "should handle finish correctly" {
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
        
        activeTrace.isFinished() shouldBe false
        
        trace.finish()
        
        activeTrace.isFinished() shouldBe true
        
        // Marks after finish should be ignored
        trace.mark("ignored")
        activeTrace.getSpans().size shouldBe 0
    }
})
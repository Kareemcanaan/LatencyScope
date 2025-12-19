package com.latencyscope

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.float
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll

class LatencyScopeConfigTest : StringSpec({
    
    "config should accept valid sampling rates" {
        checkAll(Arb.float(0.0f, 1.0f)) { samplingRate ->
            val config = LatencyScopeConfig(samplingRate = samplingRate)
            config.samplingRate shouldBe samplingRate
        }
    }
    
    "config should reject invalid sampling rates" {
        checkAll(Arb.float(-10.0f, -0.1f)) { invalidRate ->
            shouldThrow<IllegalArgumentException> {
                LatencyScopeConfig(samplingRate = invalidRate)
            }
        }
        
        checkAll(Arb.float(1.1f, 10.0f)) { invalidRate ->
            shouldThrow<IllegalArgumentException> {
                LatencyScopeConfig(samplingRate = invalidRate)
            }
        }
    }
    
    "config should accept positive values for limits and thresholds" {
        checkAll(
            Arb.int(1, 100000),
            Arb.long(1, 100000),
            Arb.long(1, 100000)
        ) { maxTraces, slowThreshold, timeout ->
            val config = LatencyScopeConfig(
                maxStoredTraces = maxTraces,
                slowTraceThresholdMs = slowThreshold,
                unfinishedTraceTimeoutMs = timeout
            )
            config.maxStoredTraces shouldBe maxTraces
            config.slowTraceThresholdMs shouldBe slowThreshold
            config.unfinishedTraceTimeoutMs shouldBe timeout
        }
    }
    
    "config should reject non-positive values" {
        checkAll(Arb.int(-100, 0)) { invalidValue ->
            shouldThrow<IllegalArgumentException> {
                LatencyScopeConfig(maxStoredTraces = invalidValue)
            }
        }
        
        checkAll(Arb.long(-100, 0)) { invalidValue ->
            shouldThrow<IllegalArgumentException> {
                LatencyScopeConfig(slowTraceThresholdMs = invalidValue)
            }
        }
        
        checkAll(Arb.long(-100, 0)) { invalidValue ->
            shouldThrow<IllegalArgumentException> {
                LatencyScopeConfig(unfinishedTraceTimeoutMs = invalidValue)
            }
        }
    }
})
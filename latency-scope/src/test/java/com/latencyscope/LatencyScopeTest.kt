package com.latencyscope

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class LatencyScopeTest : StringSpec({
    
    "should throw exception when not initialized" {
        // Reset LatencyScope state for testing
        // Note: This is a limitation of the singleton pattern for testing
        // In a real implementation, we might want to make this more testable
        
        shouldThrow<IllegalStateException> {
            LatencyScope.startTrace("test")
        }
    }
    
    "should initialize with valid config" {
        val config = LatencyScopeConfig(enabled = true)
        
        LatencyScope.initialize(config)
        
        LatencyScope.isEnabled() shouldBe true
        LatencyScope.getConfig() shouldNotBe null
    }
    
    "should report disabled when config is disabled" {
        val config = LatencyScopeConfig(enabled = false)
        
        LatencyScope.initialize(config)
        
        LatencyScope.isEnabled() shouldBe false
    }
    
    "should return null trace when disabled" {
        val config = LatencyScopeConfig(enabled = false)
        LatencyScope.initialize(config)
        
        val trace = LatencyScope.startTrace("test")
        
        trace shouldBe null
    }
})
package com.latencyscope

import kotlin.random.Random

/**
 * Strategy for determining whether a trace should be sampled (recorded).
 */
interface SamplingStrategy {
    /**
     * Determine if a trace should be sampled.
     * @return true if the trace should be recorded, false otherwise
     */
    fun shouldSample(): Boolean
}

/**
 * Sampling strategy that uses random sampling with a configurable rate.
 */
class RandomSamplingStrategy(private val rate: Float) : SamplingStrategy {
    init {
        require(rate in 0.0f..1.0f) { "Sampling rate must be between 0.0 and 1.0" }
    }
    
    override fun shouldSample(): Boolean {
        return Random.nextFloat() < rate
    }
}
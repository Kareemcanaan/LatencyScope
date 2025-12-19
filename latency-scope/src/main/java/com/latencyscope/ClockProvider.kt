package com.latencyscope

import android.os.SystemClock

/**
 * Abstraction for time measurement to enable testing with fake clocks.
 */
interface ClockProvider {
    /**
     * Returns the current time in milliseconds since Unix epoch.
     */
    fun currentTimeMillis(): Long
    
    /**
     * Returns milliseconds since boot, including time spent in sleep.
     * This is the preferred method for measuring elapsed time.
     */
    fun elapsedRealtime(): Long
}

/**
 * Production implementation using Android system clocks.
 */
class SystemClockProvider : ClockProvider {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
}

/**
 * Test implementation with controllable time for deterministic testing.
 */
class FakeClockProvider : ClockProvider {
    private var currentTime = 0L
    
    /**
     * Advance the fake clock by the specified number of milliseconds.
     */
    fun advance(millis: Long) {
        currentTime += millis
    }
    
    /**
     * Set the fake clock to a specific time.
     */
    fun setTime(millis: Long) {
        currentTime = millis
    }
    
    override fun currentTimeMillis(): Long = currentTime
    override fun elapsedRealtime(): Long = currentTime
}
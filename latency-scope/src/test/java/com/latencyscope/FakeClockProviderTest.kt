package com.latencyscope

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll

class FakeClockProviderTest : StringSpec({
    
    "fake clock should advance time correctly" {
        checkAll(Arb.long(0, 10000)) { advanceMs ->
            val clock = FakeClockProvider()
            val initialTime = clock.elapsedRealtime()
            
            clock.advance(advanceMs)
            
            clock.elapsedRealtime() shouldBe (initialTime + advanceMs)
            clock.currentTimeMillis() shouldBe (initialTime + advanceMs)
        }
    }
    
    "fake clock should set time correctly" {
        checkAll(Arb.long(0, 1000000)) { targetTime ->
            val clock = FakeClockProvider()
            
            clock.setTime(targetTime)
            
            clock.elapsedRealtime() shouldBe targetTime
            clock.currentTimeMillis() shouldBe targetTime
        }
    }
    
    "multiple advances should accumulate" {
        checkAll(
            Arb.long(0, 1000),
            Arb.long(0, 1000),
            Arb.long(0, 1000)
        ) { advance1, advance2, advance3 ->
            val clock = FakeClockProvider()
            val initialTime = clock.elapsedRealtime()
            
            clock.advance(advance1)
            clock.advance(advance2)
            clock.advance(advance3)
            
            val expectedTime = initialTime + advance1 + advance2 + advance3
            clock.elapsedRealtime() shouldBe expectedTime
        }
    }
})
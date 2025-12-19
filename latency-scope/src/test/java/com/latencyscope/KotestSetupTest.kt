package com.latencyscope

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll

/**
 * Simple test to verify Kotest property testing framework is properly configured.
 */
class KotestSetupTest : StringSpec({
    
    "kotest property testing should work" {
        checkAll(Arb.int(1, 100)) { value ->
            value shouldBe value
        }
    }
    
    "basic kotest assertions should work" {
        val result = 2 + 2
        result shouldBe 4
    }
})
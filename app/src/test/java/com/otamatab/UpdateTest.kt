package com.otamatab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    @Test fun comparesVersionsNumerically() {
        assertTrue(Update.newer("v0.1.7", "0.1.6"))
        assertTrue(Update.newer("v0.1.10", "0.1.9"))
        assertTrue(Update.newer("v1.0", "0.9.9"))
        assertFalse(Update.newer("v0.1.6", "0.1.6"))
        assertFalse(Update.newer("v0.1.5", "0.1.6"))
        assertFalse(Update.newer("v0.1", "0.1.0"))
    }
}

package com.rakhirat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun newerVersionsCompare() {
        assertTrue(Updater.newer("1.5.1", "1.5.0"))
        assertTrue(Updater.newer("v2.0.0", "1.9.9"))
        assertTrue(Updater.newer("1.10.0", "1.9.0"))
        assertFalse(Updater.newer("1.5.0", "1.5.0"))
        assertFalse(Updater.newer("1.4.9", "1.5.0"))
    }
}

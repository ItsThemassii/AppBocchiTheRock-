package com.bocchifan.app

import com.bocchifan.app.data.AppUpdater
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun comparesVersionsNumberByNumber() {
        assertTrue(AppUpdater.isNewer("1.2.1", "1.2.0"))
        assertTrue(AppUpdater.isNewer("1.3", "1.2.9"))
        assertTrue(AppUpdater.isNewer("1.2.10", "1.2.9"))
        assertTrue(AppUpdater.isNewer("2.0.0", "1.9.9"))
        assertFalse(AppUpdater.isNewer("1.2.0", "1.2.0"))
        assertFalse(AppUpdater.isNewer("1.2", "1.2.0"))
        assertFalse(AppUpdater.isNewer("1.1.0", "1.2.0"))
    }
}
